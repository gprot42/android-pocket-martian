package com.pocketmartian.app.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketmartian.app.AppDefaults
import com.pocketmartian.app.data.local.LocationRepository
import com.pocketmartian.app.data.local.SettingsRepository
import com.pocketmartian.app.data.model.Message
import com.pocketmartian.app.data.model.Usage
import com.pocketmartian.app.data.model.TextContent
import com.pocketmartian.app.data.repository.ChatProgress
import com.pocketmartian.app.data.repository.ChatRepository
import com.pocketmartian.app.data.repository.DebugLogRepository
import com.pocketmartian.app.data.repository.GeneratedImages
import com.pocketmartian.app.data.repository.ResolvedAuth
import com.pocketmartian.app.data.local.ChatTranscriptStore
import com.pocketmartian.app.data.local.StoredMessage
import com.pocketmartian.app.data.local.StoredPlacesMap
import com.pocketmartian.app.service.AnswerKeepAliveService
import com.pocketmartian.app.data.places.MapSnapshot
import com.pocketmartian.app.data.places.PlacesResult
import com.pocketmartian.app.data.places.placeOriginOf
import com.pocketmartian.app.data.repository.RequestTimingLog
import com.pocketmartian.app.data.repository.ResponseHistoryRepository
import com.pocketmartian.app.data.repository.SendTiming
import com.pocketmartian.app.data.repository.htmlToHistoryText
import com.pocketmartian.app.data.repository.SpeechToTextRepository
import com.pocketmartian.app.data.repository.appendDictation
import com.pocketmartian.app.data.repository.answerHtml
import com.pocketmartian.app.data.repository.wantsFreshLocation
import com.pocketmartian.app.data.repository.SuperGrokAuthRepository
import com.pocketmartian.app.data.share.IncomingShare
import com.pocketmartian.app.data.share.IncomingShareRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/** Max dimension for resized image before base64 encoding */
private const val MAX_IMAGE_DIMENSION = 1024

/** JPEG quality for base64 encoding */
private const val JPEG_QUALITY = 85

/** Status shown while the model is running a web search. */
internal const val SEARCH_STATUS = "Searching the web\u2026"

/** Max images the user can attach to a single prompt (API / payload safety). */
const val MAX_ATTACHED_IMAGES = 10

/** How long after a send Stop is ignored; see [ChatViewModel.cancelSend]. */
internal const val STOP_GRACE_MS = 700L

/** Pictures from the last answer sent again with a follow-up, so they can be edited. */
internal const val MAX_RESENT_IMAGES = 2

/** Newest assistant turns kept as context (each with its paired user prompt). */
internal const val MAX_HISTORY_ASSISTANT_TURNS = 10

/**
 * Character budget for prior turns sent with each prompt. HTML replies run to several
 * KB each; ten of them is 30–60k characters of prompt, which slows time-to-first-token
 * and costs input tokens on every send. Oldest turns are dropped first; the most recent
 * exchange is always kept.
 */
internal const val MAX_HISTORY_CHARS = 24_000

/**
 * How long a send may wait for a fresh GPS fix when the cache is stale. The warm-up on
 * app start usually fills the cache already; beyond this we fall back to last-known
 * coordinates rather than holding the whole query for the 25 s GPS session.
 */
internal const val SEND_LOCATION_WAIT_MS = 3_000L

/** Longer for a search that can't be done without a position: Grok has asked for it. */
internal const val PLACES_LOCATION_WAIT_MS = 8_000L

/**
 * Smallest gap between UI updates while text streams in. Repainting on every token
 * would recompose dozens of times a second for no visible benefit.
 */
private const val STREAM_UI_INTERVAL_MS = 80L

/**
 * Trim [messages] to the last [maxAssistantTurns] assistant replies (plus their user
 * prompts), then drop oldest turns until the total content fits [maxChars].
 */
internal fun trimHistory(
    messages: List<ChatUiMessage>,
    maxAssistantTurns: Int = MAX_HISTORY_ASSISTANT_TURNS,
    maxChars: Int = MAX_HISTORY_CHARS
): List<ChatUiMessage> {
    var assistantCount = 0
    val recent = withoutUnanswered(messages).reversed()
        .takeWhile { msg ->
            if (msg.role == "assistant") assistantCount++
            assistantCount <= maxAssistantTurns
        }
        .reversed()
    if (recent.isEmpty()) return recent

    // Keep the newest exchange whole even if it alone exceeds the budget.
    val lastUserIdx = recent.indexOfLast { it.role == "user" }
    val minimumStart = if (lastUserIdx >= 0) lastUserIdx else recent.lastIndex
    var start = 0
    var total = recent.sumOf { it.content.length }
    while (total > maxChars && start < minimumStart) {
        total -= recent[start].content.length
        start++
    }
    return recent.subList(start, recent.size)
}

/**
 * The conversation without prompts that never got an answer (the send failed). Left in,
 * they reached the model as questions still waiting, and it answered them too: asked for
 * the nearest 7-Eleven, Grok first explained Aurora Store, from a prompt whose send had
 * failed earlier.
 */
internal fun withoutUnanswered(messages: List<ChatUiMessage>): List<ChatUiMessage> =
    messages.filterIndexed { i, msg ->
        msg.role != "user" || messages.getOrNull(i + 1)?.role == "assistant"
    }

/**
 * The prompt a Retry is about to send again, when it is the last message and failed: it
 * is taken off, so the retry replaces it rather than adding a copy under it. Not when it
 * carried pictures, which the retry wouldn't send again.
 */
internal fun withoutFailedPrompt(messages: List<ChatUiMessage>, prompt: String): List<ChatUiMessage> {
    val last = messages.lastOrNull() ?: return messages
    return if (last.role == "user" && last.content == prompt && !last.hasImage) messages.dropLast(1) else messages
}

/** An answer cut off by a dropped connection, in the reply format, with a note saying so. */
internal fun incompleteAnswer(partial: String, responseFormat: String): String =
    if (responseFormat == "markdown") {
        "$partial\n\n_The connection dropped here, so this answer is incomplete._"
    } else {
        answerHtml(withoutOpenTag(partial)) + "<p><em>The connection dropped here, so this answer is incomplete.</em></p>"
    }

/** Without a tag cut off half-way (`<a href="https://www.exam`), which would swallow whatever follows. */
private fun withoutOpenTag(html: String): String = html.replace(Regex("<([/!a-zA-Z][^>]*)?$"), "").trimEnd()

/**
 * What an answer's tokens cost at [rates] (US dollars per million, in and out). Those
 * served at priority, a part of [usage], cost [AppDefaults.PRIORITY_PRICE_MULTIPLIER] times as much.
 */
internal fun tokenCostUsd(usage: Usage, priorityUsage: Usage?, rates: Pair<Double, Double>): Double {
    fun price(u: Usage) = (u.prompt_tokens * rates.first + u.completion_tokens * rates.second) / 1_000_000.0
    return price(usage) + (priorityUsage?.let { price(it) } ?: 0.0) * (AppDefaults.PRIORITY_PRICE_MULTIPLIER - 1.0)
}

/** Per-1M-token prices (input, output) for known chat models. */
private fun costRatesPerMillion(model: String): Pair<Double, Double> = when (model) {
    AppDefaults.MODEL_GROK_4_7, AppDefaults.MODEL_GROK_4_6 -> 2.00 to 6.00
    else -> 2.00 to 6.00
}

data class AttachedImage(
    val uri: Uri,
    val base64: String
)

/**
 * A prompt typed while a reply was still arriving. The composer invites drafting the
 * next prompt, so Send holds it here and fires it once the current reply lands.
 */
data class QueuedPrompt(
    val text: String,
    val images: List<AttachedImage>
)

/** The saved form of a message, and the way back. Images are kept as their locations. */
internal fun ChatUiMessage.toStored(): StoredMessage = StoredMessage(
    id = id,
    role = role,
    content = content,
    imageUris = imageUris.map { it.toString() },
    model = model,
    usedWebSearch = usedWebSearch,
    citations = citations,
    placeMaps = placeMaps.map { StoredPlacesMap(it.places, it.image?.toString()) },
    promptTokens = costInfo?.promptTokens,
    completionTokens = costInfo?.completionTokens,
    totalTokens = costInfo?.totalTokens,
    estimatedCostUsd = costInfo?.estimatedCostUsd
)

internal fun StoredMessage.toUiMessage(): ChatUiMessage = ChatUiMessage(
    id = id,
    role = role,
    content = content,
    // A location that the next run cannot read simply shows nothing; the words remain.
    imageUris = imageUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() },
    model = model,
    usedWebSearch = usedWebSearch,
    citations = citations,
    placeMaps = storedPlaceMaps().mapNotNull { stored ->
        // Gson fills in nothing for what an older or damaged file lacks.
        runCatching {
            stored.places.takeIf { it.places.isNotEmpty() && it.origin != null }
                ?.let { ShownPlaces(it, stored.image?.let(Uri::parse)) }
        }.getOrNull()
    },
    costInfo = if (promptTokens != null && completionTokens != null && totalTokens != null &&
        estimatedCostUsd != null
    ) {
        CostInfo(promptTokens, completionTokens, totalTokens, estimatedCostUsd)
    } else {
        null
    }
)

/** The places saved with a message, whichever version saved it. */
internal fun StoredMessage.storedPlaceMaps(): List<StoredPlacesMap> =
    placeMaps ?: listOfNotNull(places?.let { StoredPlacesMap(it, placesMap) })

/** Places Grok looked up, with the picture of their map when it could be drawn. */
data class ShownPlaces(val places: PlacesResult, val image: Uri?)

/** Message text used when a prompt carries only images and no typed words. */
internal fun imageOnlyPlaceholder(count: Int): String =
    if (count == 1) "[Image]" else "[$count images]"

data class ChatUiMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val role: String,
    val content: String,
    val costInfo: CostInfo? = null,
    /**
     * Where the images sent with this prompt live. Kept so the transcript can show the
     * pictures themselves instead of a placeholder icon. Locations are stored rather
     * than the base64 copies: ten resized photos would be several MB of state per
     * message, while the loader can decode and cache from the location for free.
     * These stay readable for the life of the process, which is exactly how long the
     * in-memory chat history lives.
     */
    val imageUris: List<Uri> = emptyList(),
    val model: String? = null,
    val usedWebSearch: Boolean = false,
    val citations: List<String> = emptyList(),
    /** Places Grok looked up for this answer, each set shown under it on a map. */
    val placeMaps: List<ShownPlaces> = emptyList()
) {
    val imageCount: Int get() = imageUris.size
    val hasImage: Boolean get() = imageCount > 0

    /** Images with no typed words: the bubble shows the pictures, not the placeholder. */
    val isImageOnly: Boolean
        get() = hasImage && content == imageOnlyPlaceholder(imageCount)
}

data class CostInfo(
    val promptTokens: Int,
    val completionTokens: Int,
    val totalTokens: Int,
    val estimatedCostUsd: Double
) {
    fun formatted(): String =
        "%,d in / %,d out tokens  ~ $%.6f"
            .format(promptTokens, completionTokens, estimatedCostUsd)
}

enum class Dictation { IDLE, LISTENING, TRANSCRIBING }

data class ChatUiState(
    val messages: List<ChatUiMessage> = emptyList(),
    val prompt: String = "",
    val attachedImages: List<AttachedImage> = emptyList(),
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val showCost: Boolean = false,
    val debugMode: Boolean = false,
    val responseFormat: String = "html",
    val fontSize: Float = 14f,
    val chatModel: String = AppDefaults.DEFAULT_MODEL,
    val lastSentPrompt: String = "",
    /** Answer text received so far on the in-flight reply (empty until the model writes). */
    val streamingText: String = "",
    /** What the model is doing right now, e.g. searching the web. */
    val streamingStatus: String? = null,
    /** When true, chat attaches approximate GPS (if OS permission granted). */
    val locationEnabled: Boolean = true,
    /** Prompt typed while a reply was in flight; sent automatically when it lands. */
    val queuedPrompt: QueuedPrompt? = null,
    /** Speaking the prompt instead of typing it. */
    val dictation: Dictation = Dictation.IDLE,
    /** Seconds recorded so far while [dictation] is LISTENING. */
    val dictationSeconds: Int = 0
) {
    val hasAttachedImages: Boolean get() = attachedImages.isNotEmpty()

    /** Send is offered whenever there is something to send, in flight or not. */
    val canSend: Boolean get() = prompt.isNotBlank() || hasAttachedImages
}

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val settingsRepository: SettingsRepository,
    private val superGrokAuthRepository: SuperGrokAuthRepository,
    private val locationRepository: LocationRepository,
    private val debugLogRepository: DebugLogRepository,
    private val responseHistoryRepository: ResponseHistoryRepository,
    private val transcriptStore: ChatTranscriptStore,
    private val requestTimingLog: RequestTimingLog,
    private val speechToText: SpeechToTextRepository,
    private val incomingShareRepository: IncomingShareRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState

    /** The in-flight reply, so it can be stopped instead of locking the composer. */
    private var sendJob: Job? = null

    /** When the current reply was asked for (uptime ms), for the Stop grace period. */
    private var sendStartedAt = 0L

    /**
     * Which send the screen is showing; 0 when none. Progress and results carry the id of
     * the send they belong to, and anything from a send that was stopped, or replaced by
     * New chat, is dropped rather than written over what the screen shows now.
     */
    private var activeSendId = 0
    private var sendCounter = 0

    /** Pending write of the conversation to disk; replaced on every change. */
    private var saveJob: Job? = null

    /** How long the conversation must sit still before it is written to disk. */
    private val saveDebounceMs = 400L

    /**
     * Keep the conversation on disk, a moment after it settles.
     *
     * Every answer, and every keystroke of a draft, is a reason to save; writing on each
     * one would be pointless I/O, so the write is deferred and the previous one dropped.
     * The gap is short because the event being insured against — the process ending —
     * arrives without warning.
     */
    private fun rememberConversation() {
        saveJob?.cancel()
        val state = _uiState.value
        saveJob = viewModelScope.launch {
            delay(saveDebounceMs)
            transcriptStore.save(state.messages.map { it.toStored() }, state.prompt)
        }
    }

    /** Put back the conversation the last run was having, if this run has not started one. */
    private fun restoreConversation() {
        viewModelScope.launch {
            val saved = transcriptStore.load()
            // Pictures Grok made for conversations that are gone are no use to anyone.
            withContext(Dispatchers.IO) {
                runCatching {
                    GeneratedImages.purgeUnreferenced(
                        context,
                        keep = saved.messages.flatMap { it.imageUris }
                            .mapNotNull { runCatching { Uri.parse(it).path }.getOrNull() }
                            .toSet()
                    )
                    MapSnapshot.purgeUnreferenced(
                        context,
                        keep = saved.messages.flatMap { it.storedPlaceMaps() }.mapNotNull { it.image }
                            .mapNotNull { runCatching { Uri.parse(it).path }.getOrNull() }
                            .toSet()
                    )
                }
            }
            if (saved.isEmpty) return@launch
            val state = _uiState.value
            // Anything the user has already done this run wins over what was on disk.
            _uiState.value = state.copy(
                messages = if (state.messages.isEmpty()) saved.messages.map { it.toUiMessage() } else state.messages,
                prompt = if (state.prompt.isBlank()) saved.draft else state.prompt
            )
        }
    }

    init {
        restoreConversation()
        // Open the TLS connection to api.x.ai now so the first send doesn't pay for it.
        chatRepository.warmUpConnection(force = true)
        viewModelScope.launch {
            settingsRepository.showCost.collect { show ->
                _uiState.value = _uiState.value.copy(showCost = show)
            }
        }
        viewModelScope.launch {
            settingsRepository.debugMode.collect { debug ->
                _uiState.value = _uiState.value.copy(debugMode = debug)
            }
        }
        viewModelScope.launch {
            settingsRepository.responseFormat.collect { format ->
                _uiState.value = _uiState.value.copy(responseFormat = format)
            }
        }
        viewModelScope.launch {
            settingsRepository.fontSize.collect { size ->
                _uiState.value = _uiState.value.copy(fontSize = size)
            }
        }
        viewModelScope.launch {
            settingsRepository.chatModel.collect { model ->
                _uiState.value = _uiState.value.copy(chatModel = model)
            }
        }
        viewModelScope.launch {
            settingsRepository.locationEnabled.collect { enabled ->
                _uiState.value = _uiState.value.copy(locationEnabled = enabled)
                // MainActivity already warms GPS on app start; re-trigger here when the
                // user toggles the setting (or grants permission) without leaving chat.
                if (enabled) {
                    locationRepository.startGpsWarmup()
                } else {
                    locationRepository.stopGpsWarmup()
                }
            }
        }
        viewModelScope.launch {
            incomingShareRepository.pending.collect { share ->
                if (share != null) {
                    incomingShareRepository.consume()
                    applyIncomingShare(share)
                }
            }
        }
    }

    /** Prefill the composer from an Android share / process-text intent. Does not auto-send. */
    fun applyIncomingShare(share: IncomingShare) {
        val incomingText = share.text?.trim().orEmpty()
        if (incomingText.isNotEmpty()) {
            val existing = _uiState.value.prompt
            val merged = if (existing.isBlank()) {
                incomingText
            } else {
                existing.trimEnd() + "\n\n" + incomingText
            }
            _uiState.value = _uiState.value.copy(prompt = merged, errorMessage = null)
        }
        val uris = share.imageUris.mapNotNull { raw ->
            runCatching { Uri.parse(raw) }.getOrNull()
                ?.takeIf { it != Uri.EMPTY && !it.scheme.isNullOrBlank() }
        }
        if (uris.isNotEmpty()) {
            attachImages(uris)
        }
    }

    /** Counts the seconds while listening; also notices the recorder stopping itself. */
    private var dictationTicker: Job? = null

    /** Start listening. The screen has already been granted the microphone. */
    fun startDictation() {
        if (_uiState.value.dictation != Dictation.IDLE) return
        if (!speechToText.start()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Couldn't open the microphone.")
            return
        }
        _uiState.value = _uiState.value.copy(dictation = Dictation.LISTENING, dictationSeconds = 0, errorMessage = null)
        dictationTicker?.cancel()
        dictationTicker = viewModelScope.launch {
            while (_uiState.value.dictation == Dictation.LISTENING) {
                _uiState.value = _uiState.value.copy(dictationSeconds = speechToText.recordedSeconds().toInt())
                // It stops by itself at the length limit; finish as if the user had tapped.
                if (!speechToText.isRecording) {
                    finishDictation()
                    break
                }
                delay(250)
            }
        }
    }

    /** Stop listening and turn what was said into prompt text. */
    fun finishDictation() {
        if (_uiState.value.dictation != Dictation.LISTENING) return
        _uiState.value = _uiState.value.copy(dictation = Dictation.TRANSCRIBING)
        viewModelScope.launch {
            val timing = SendTiming()
            timing.note("kind", "speech-to-text")
            timing.note("model", SpeechToTextRepository.MODEL)
            val limited = speechToText.reachedLimit
            val wav = speechToText.stop()
            if (wav == null) {
                _uiState.value = _uiState.value.copy(
                    dictation = Dictation.IDLE,
                    errorMessage = "Didn't catch anything. Tap the microphone and speak, then tap it again."
                )
                return@launch
            }
            val audioSeconds = (wav.size - 44) / 32_000.0
            val auth = superGrokAuthRepository.resolveAuth()
            timing.mark(SendTiming.Mark.AUTH)
            val token = (auth as? ResolvedAuth.Ok)?.bearerToken
            if (token == null) {
                _uiState.value = _uiState.value.copy(
                    dictation = Dictation.IDLE,
                    errorMessage = (auth as? ResolvedAuth.Missing)?.message ?: "Sign in or add an API key to dictate."
                )
                return@launch
            }
            val result = speechToText.transcribe(token, wav, timing)
            val audio = "%.1f s of audio".format(audioSeconds)
            requestTimingLog.record(
                timing.summary(
                    result.fold(
                        onSuccess = { "ok, ${it.text.split(Regex("\\s+")).size} words from $audio" + (it.language?.let { l -> " ($l)" } ?: "") },
                        onFailure = { "error: ${it.message.orEmpty().take(120)} ($audio)" }
                    )
                )
            )
            _uiState.value = result.fold(
                onSuccess = { transcript ->
                    _uiState.value.copy(
                        dictation = Dictation.IDLE,
                        prompt = appendDictation(_uiState.value.prompt, transcript.text),
                        errorMessage = if (limited) "Stopped listening after ${SpeechToTextRepository.MAX_SECONDS / 60} minutes." else null
                    )
                },
                onFailure = { error ->
                    _uiState.value.copy(dictation = Dictation.IDLE, errorMessage = error.message)
                }
            )
            rememberConversation()
        }
    }

    /** Stop listening and throw the recording away. */
    fun cancelDictation() {
        dictationTicker?.cancel()
        speechToText.cancel()
        _uiState.value = _uiState.value.copy(dictation = Dictation.IDLE, dictationSeconds = 0)
    }

    /**
     * For a reply given up rather than finished. The job's own ending can't be relied on
     * for it: cancelled while waiting to retry, or with this screen, it ends before
     * isSending is false, and "Grok is answering" stayed up with nothing in flight.
     */
    private fun stopKeepAlive() = AnswerKeepAliveService.stop(context)

    override fun onCleared() {
        stopKeepAlive()
        // Never leave the microphone running behind a closed screen.
        speechToText.cancel()
        super.onCleared()
    }

    fun updatePrompt(prompt: String) {
        val before = _uiState.value.prompt
        _uiState.value = _uiState.value.copy(prompt = prompt, errorMessage = null)
        rememberConversation()
        // User started composing: make sure a warm connection is waiting for them.
        if (before.isBlank() && prompt.isNotBlank()) chatRepository.warmUpConnection()
        // A prompt about where the phone is ("trains from here"): start the GPS now, while
        // it is being typed, so a fix is likely ready by Send. Once per such draft, not on
        // every keystroke, and not straight after a failed fix (one is being retried).
        if (_uiState.value.locationEnabled && wantsFreshLocation(prompt) && !wantsFreshLocation(before) &&
            !locationRepository.fixRecentlyFailed()
        ) {
            locationRepository.startGpsWarmup()
        }
    }

    fun attachImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val current = _uiState.value.attachedImages
            val remaining = MAX_ATTACHED_IMAGES - current.size
            if (remaining <= 0) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "You can attach up to $MAX_ATTACHED_IMAGES images."
                )
                return@launch
            }

            val existingUris = current.map { it.uri }.toSet()
            val candidates = uris.filterNot { it in existingUris }
            if (candidates.isEmpty()) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Those images are already attached."
                )
                return@launch
            }

            val hitLimit = candidates.size > remaining
            val toAdd = candidates.take(remaining)
            val loaded = mutableListOf<AttachedImage>()
            var lastError: String? = null
            for (uri in toAdd) {
                try {
                    // Off the main thread: decoding ten camera photos there froze the screen.
                    loaded += AttachedImage(uri = uri, base64 = withContext(Dispatchers.IO) { uriToBase64(uri) })
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    // OutOfMemoryError included: one huge picture must not take the app down.
                    lastError = e.message ?: e.javaClass.simpleName
                }
            }

            val errorMessage = when {
                loaded.isEmpty() ->
                    "Failed to load image: ${lastError ?: "unknown error"}"
                lastError != null && hitLimit ->
                    "Some images failed to load: $lastError (max $MAX_ATTACHED_IMAGES images)"
                lastError != null ->
                    "Some images failed to load: $lastError"
                hitLimit ->
                    "Attached ${loaded.size} image(s) (max $MAX_ATTACHED_IMAGES images)."
                else -> null
            }

            // Read again: the user may have removed or added pictures while these loaded.
            val now = _uiState.value.attachedImages
            _uiState.value = _uiState.value.copy(
                attachedImages = (now + loaded).distinctBy { it.uri }.take(MAX_ATTACHED_IMAGES),
                errorMessage = errorMessage
            )
        }
    }

    /** Convenience for single-image callers (e.g. share intents). */
    fun attachImage(uri: Uri) = attachImages(listOf(uri))

    /**
     * Attach a page from the document scanner. The scanner has already sized and
     * encoded it for legible print, so the file is sent as is: pushing it through the
     * photo path would shrink it to the photo ceiling and recompress it, which is
     * exactly what makes small text unreadable.
     */
    fun attachScannedPage(uri: Uri) {
        viewModelScope.launch {
            val current = _uiState.value.attachedImages
            if (current.size >= MAX_ATTACHED_IMAGES) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "You can attach up to $MAX_ATTACHED_IMAGES images."
                )
                return@launch
            }
            try {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalArgumentException("Cannot open scanned page")
                }
                val page = AttachedImage(
                    uri = uri,
                    base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                )
                _uiState.value = _uiState.value.copy(
                    attachedImages = _uiState.value.attachedImages + page,
                    errorMessage = null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Failed to attach scan: ${e.message ?: "unknown error"}"
                )
            }
        }
    }

    fun removeImage(uri: Uri) {
        _uiState.value = _uiState.value.copy(
            attachedImages = _uiState.value.attachedImages.filterNot { it.uri == uri },
            errorMessage = null
        )
    }

    fun clearAttachedImages() {
        _uiState.value = _uiState.value.copy(
            attachedImages = emptyList(),
            errorMessage = null
        )
    }

    fun sendPrompt() {
        val prompt = _uiState.value.prompt.trim()
        val attachedImages = _uiState.value.attachedImages
        val imageBase64List = attachedImages.map { it.base64 }

        if (prompt.isEmpty() && imageBase64List.isEmpty()) return

        // A reply is still arriving: hold this one instead of refusing it. The composer
        // says "next prompt", so Send has to mean something while waiting.
        if (_uiState.value.isSending) {
            // A second prompt queued while the first still waits used to replace it
            // without a word. It is added to it instead, so both are asked.
            val earlier = _uiState.value.queuedPrompt
            val queued = if (earlier == null) {
                QueuedPrompt(text = prompt, images = attachedImages)
            } else {
                QueuedPrompt(
                    text = listOf(earlier.text, prompt).filter { it.isNotBlank() }.joinToString("\n\n"),
                    images = (earlier.images + attachedImages).distinctBy { it.uri }.take(MAX_ATTACHED_IMAGES)
                )
            }
            _uiState.value = _uiState.value.copy(
                queuedPrompt = queued,
                prompt = "",
                attachedImages = emptyList(),
                errorMessage = null
            )
            return
        }

        // Show the prompt as sent and empty the composer now, before anything that can
        // take time (signing in, reading settings). Until this happened inside the
        // coroutine below, the prompt sat in the composer with Send still live for that
        // moment, and a second tap sent it again: two bubbles, two paid requests.
        val previousMessages = _uiState.value.messages
        val displayText = if (prompt.isNotEmpty()) {
            prompt
        } else {
            imageOnlyPlaceholder(imageBase64List.size)
        }
        val optimisticMessages = previousMessages + ChatUiMessage(
            role = "user",
            content = displayText,
            imageUris = attachedImages.map { it.uri }
        )
        sendStartedAt = SystemClock.uptimeMillis()
        val sendId = ++sendCounter
        activeSendId = sendId
        _uiState.value = _uiState.value.copy(
            messages = optimisticMessages,
            prompt = "",
            attachedImages = emptyList(),
            isSending = true,
            errorMessage = null,
            lastSentPrompt = prompt,
            streamingText = "",
            streamingStatus = "Thinking\u2026"
        )

        // Not frozen by Android while the answer arrives, if the user switches apps.
        AnswerKeepAliveService.start(context)
        sendJob = viewModelScope.launch {
            val timing = SendTiming()
            var timingRecorded = false
            coroutineContext[Job]?.invokeOnCompletion { cause ->
                if (cause != null && !timingRecorded) requestTimingLog.record(timing.summary("stopped"))
                // Once nothing is in flight. A queued prompt sent next starts it again.
                if (!_uiState.value.isSending) AnswerKeepAliveService.stop(context)
            }
            // Only a prompt whose answer depends on where the phone is waits for a GPS
            // fix; anything else goes at once with whatever location is already known.
            // Every prompt used to wait up to three seconds for satellites whenever the
            // last fix was over ten minutes old, indoors usually in vain.
            val wantsLocation = wantsFreshLocation(prompt)
            val gpsJustFailed = wantsLocation && locationRepository.fixRecentlyFailed()
            val freshLocation = wantsLocation && !gpsJustFailed
            // Kick off the lookup immediately so it overlaps with auth and settings reads.
            val locationDeferred = async {
                if (settingsRepository.locationEnabled.first()) {
                    runCatching {
                        locationRepository
                            .getApproximateLocation(
                                waitTimeoutMs = SEND_LOCATION_WAIT_MS,
                                allowFreshFix = freshLocation
                            )
                    }.getOrNull()
                } else {
                    null
                }.also {
                    timing.mark(SendTiming.Mark.LOCATION)
                    timing.note(
                        "location",
                        when {
                            gpsJustFailed -> if (it == null) "none (GPS failed recently, not waited for)" else "(GPS failed recently, used what was known)"
                            it == null -> if (freshLocation) "none (waited for GPS)" else "none"
                            freshLocation -> "(could wait for GPS)"
                            else -> "(known only)"
                        }
                    )
                }
            }

            val auth = superGrokAuthRepository.resolveAuth()
            timing.mark(SendTiming.Mark.AUTH)
            val apiKey = when (auth) {
                is ResolvedAuth.Ok -> auth.bearerToken
                is ResolvedAuth.Missing -> {
                    locationDeferred.cancel()
                    // Not sent after all: take the bubble back and return the prompt.
                    val now = _uiState.value
                    _uiState.value = now.copy(
                        messages = previousMessages,
                        prompt = now.prompt.ifBlank { prompt },
                        attachedImages = now.attachedImages.ifEmpty { attachedImages },
                        isSending = false,
                        streamingText = "",
                        streamingStatus = null,
                        queuedPrompt = null,
                        errorMessage = auth.message
                    )
                    return@launch
                }
            }

            val debugMode = settingsRepository.debugMode.first()
            val chatModel = settingsRepository.chatModel.first()
            val imagesEnabled = settingsRepository.imagesEnabled.first()
            val priority = settingsRepository.priority.first()

            // Recent turns only, within a character budget (see trimHistory). The turns
            // are chosen on their stored text, then past answers go as plain words: the
            // same conversation, never more to send than before (see htmlToHistoryText).
            val history = trimHistory(previousMessages)
                .map { msg ->
                    Message(
                        role = msg.role,
                        text = if (msg.role == "assistant") {
                            // The picture itself is not resent, but the model should know it made one.
                            val made = if (msg.hasImage) "[You made ${msg.imageCount} picture(s) here.] " else ""
                            made + htmlToHistoryText(msg.content)
                        } else {
                            msg.content
                        }
                    )
                }

            // A follow-up to a picture ("now make it night") needs the picture: requests
            // are not stored at xAI, so the last answer's pictures go along with this one.
            val previousImages = if (imagesEnabled) {
                previousMessages.lastOrNull()
                    ?.takeIf { it.role == "assistant" }
                    ?.imageUris
                    ?.takeLast(MAX_RESENT_IMAGES)
                    ?.mapNotNull { uri -> withContext(Dispatchers.IO) { runCatching { uriToBase64(uri) }.getOrNull() } }
                    .orEmpty()
            } else {
                emptyList()
            }

            val location = locationDeferred.await()

            // Progress arrives on a network thread; StateFlow assignment is safe there.
            // The screen takes new text at most every STREAM_UI_INTERVAL_MS, and what
            // arrives in between is shown by a flush once the interval is up. Without that,
            // the last words before a pause (a web search) stayed hidden until the next
            // words came, and the reply stopped mid-sentence for as long as the search took.
            val streamed = StringBuilder()
            var lastUiUpdate = 0L
            var pendingFlush: Job? = null
            fun showStreamed(status: String?) {
                val text = synchronized(streamed) {
                    lastUiUpdate = System.currentTimeMillis()
                    streamed.toString()
                }
                _uiState.value = _uiState.value.copy(streamingText = text, streamingStatus = status)
            }

            val result = chatRepository.sendMessage(
                apiKey = apiKey,
                text = prompt,
                imageBase64List = imageBase64List,
                history = history,
                debugMode = debugMode,
                responseFormat = _uiState.value.responseFormat,
                model = chatModel,
                locationContext = location?.toInstructionSnippet(),
                placesOrigin = location?.let { placeOriginOf(it) },
                locate = {
                    if (settingsRepository.locationEnabled.first()) {
                        locationRepository.getApproximateLocation(waitTimeoutMs = PLACES_LOCATION_WAIT_MS)
                            ?.let { placeOriginOf(it) }
                    } else {
                        null
                    }
                },
                imagesEnabled = imagesEnabled,
                priority = priority,
                previousImagesBase64 = previousImages,
                onProgress = { progress ->
                    // Progress arrives on a network thread while the main thread also
                    // changes this state (typing, Stop, New chat). Read-copy-write from both
                    // could undo each other: a keystroke reverted, a Stop brought back. All
                    // of it is applied on the main thread, in order.
                    viewModelScope.launch(Dispatchers.Main.immediate) {
                    if (activeSendId != sendId) return@launch
                    when (progress) {
                        is ChatProgress.Searching -> {
                            if (_uiState.value.streamingStatus != SEARCH_STATUS) {
                                pendingFlush?.cancel()
                                showStreamed(SEARCH_STATUS)
                            }
                        }
                        is ChatProgress.Status -> {
                            pendingFlush?.cancel()
                            showStreamed(progress.text)
                        }
                        is ChatProgress.Restarted -> {
                            pendingFlush?.cancel()
                            synchronized(streamed) {
                                streamed.setLength(0)
                                lastUiUpdate = 0L
                            }
                            _uiState.value = _uiState.value.copy(
                                streamingText = "",
                                streamingStatus = "Retrying\u2026"
                            )
                        }
                        is ChatProgress.Delta -> {
                            val due = synchronized(streamed) {
                                streamed.append(progress.text)
                                System.currentTimeMillis() - lastUiUpdate >= STREAM_UI_INTERVAL_MS
                            }
                            if (due) {
                                pendingFlush?.cancel()
                                showStreamed(null)
                            } else if (pendingFlush?.isActive != true) {
                                pendingFlush = viewModelScope.launch {
                                    delay(STREAM_UI_INTERVAL_MS)
                                    if (_uiState.value.isSending && activeSendId == sendId) showStreamed(null)
                                }
                            }
                        }
                    }
                    }
                },
                timing = timing
            )
            // Stopped or replaced while waiting: nothing of this send belongs on screen.
            coroutineContext.ensureActive()
            if (activeSendId != sendId) return@launch
            timing.mark(SendTiming.Mark.DONE)
            pendingFlush?.cancel()
            _uiState.value = result.fold(
                onSuccess = { response ->
                    val costInfo = response.usage?.let { usage ->
                        val cost = tokenCostUsd(usage, response.priorityUsage, costRatesPerMillion(chatModel)) +
                                response.images.size * AppDefaults.IMAGE_COST_USD
                        CostInfo(
                            promptTokens = usage.prompt_tokens,
                            completionTokens = usage.completion_tokens,
                            totalTokens = usage.total_tokens,
                            estimatedCostUsd = cost
                        )
                    }
                    responseHistoryRepository.add(
                        prompt = displayText,
                        response = response.assistantMessage
                    )
                    _uiState.value.copy(
                        messages = optimisticMessages + ChatUiMessage(
                            role = "assistant",
                            content = response.assistantMessage,
                            costInfo = costInfo,
                            model = response.model.ifBlank { null },
                            usedWebSearch = response.usedWebSearch,
                            citations = response.citations,
                            imageUris = response.images.map { Uri.fromFile(it) },
                            placeMaps = response.placeMaps.map { ShownPlaces(it.places, it.image?.let(Uri::fromFile)) }
                        ),
                        isSending = false,
                        streamingText = "",
                        streamingStatus = null
                    )
                },
                onFailure = { error ->
                    // Part of the answer arrived before the connection broke: keep it,
                    // marked as cut short, rather than wiping what was already read.
                    val partial = synchronized(streamed) { streamed.toString() }.trim()
                    val kept = if (partial.isEmpty()) {
                        _uiState.value.messages
                    } else {
                        _uiState.value.messages + ChatUiMessage(
                            role = "assistant",
                            content = incompleteAnswer(partial, _uiState.value.responseFormat),
                            model = chatModel
                        )
                    }
                    _uiState.value.copy(
                        messages = kept,
                        isSending = false,
                        streamingText = "",
                        streamingStatus = null,
                        errorMessage = error.message ?: "Unable to send prompt."
                    )
                }
            )

            rememberConversation()
            requestTimingLog.record(
                timing.summary(
                    result.fold(
                        onSuccess = { "ok, ${"%,d".format(it.assistantMessage.length)} chars" },
                        onFailure = { "error: ${it.message.orEmpty().lineSequence().first().take(120)}" }
                    )
                )
            )
            timingRecorded = true

            if (result.isSuccess) {
                sendQueuedPrompt()
            } else {
                // Don't fire a queued prompt straight into the same failure; hand it
                // back to the composer so the user decides.
                restoreQueuedPromptToComposer()
            }
        }
    }

    /**
     * Stop the reply that is arriving. Leaves the conversation as it stands and frees
     * the composer immediately, instead of waiting out the 30-minute call timeout.
     */
    fun cancelSend() {
        // Send becomes Stop the moment it is tapped, so the second tap of a double tap
        // landed on Stop and cancelled the reply just asked for, before it was even sent.
        // Timed from the send itself: the screen can redraw after that second tap.
        if (SystemClock.uptimeMillis() - sendStartedAt < STOP_GRACE_MS) return
        activeSendId = 0
        val job = sendJob
        sendJob = null
        job?.cancel()
        _uiState.value = _uiState.value.copy(
            isSending = false,
            streamingText = "",
            streamingStatus = null
        )
        stopKeepAlive()
        restoreQueuedPromptToComposer()
    }

    /** Send whatever was queued while the last reply was arriving. */
    private fun sendQueuedPrompt() {
        val queued = _uiState.value.queuedPrompt ?: return
        _uiState.value = _uiState.value.copy(
            queuedPrompt = null,
            prompt = queued.text,
            attachedImages = queued.images
        )
        sendPrompt()
    }

    /** Put a queued prompt back in the composer without sending it. */
    private fun restoreQueuedPromptToComposer() {
        val queued = _uiState.value.queuedPrompt ?: return
        val current = _uiState.value
        _uiState.value = current.copy(
            queuedPrompt = null,
            // Never clobber something the user has since typed.
            prompt = if (current.prompt.isBlank()) queued.text else current.prompt,
            attachedImages = if (current.attachedImages.isEmpty()) {
                queued.images
            } else {
                current.attachedImages
            }
        )
    }

    /** Drop a queued prompt entirely (user dismissed it). */
    fun clearQueuedPrompt() {
        _uiState.value = _uiState.value.copy(queuedPrompt = null)
    }

    fun clearDebugLogs() {
        debugLogRepository.clear()
    }

    /**
     * Clear the conversation. Also stops anything in flight: leaving [isSending] set
     * here left an empty screen with a dead Send button and no way back.
     */
    /** The conversation as it was before the last New chat, for Undo. */
    private var beforeNewChat: List<ChatUiMessage>? = null

    /**
     * Start a new chat, keeping the old one for a moment so it can be put back. New chat
     * is now an icon in the top bar, which is easier to hit by accident than the word.
     */
    fun startNewChat() {
        // Only a conversation is worth keeping for Undo: a second tap on an empty chat
        // used to replace it with nothing, and the saved copy was already deleted.
        _uiState.value.messages.takeIf { it.isNotEmpty() }?.let { beforeNewChat = it }
        // A prompt queued for the old chat goes back in the composer rather than vanishing.
        restoreQueuedPromptToComposer()
        clearMessages()
    }

    /** Put back the conversation the last New chat cleared, if nothing has been sent since. */
    fun undoNewChat() {
        val previous = beforeNewChat ?: return
        beforeNewChat = null
        if (_uiState.value.messages.isNotEmpty() || _uiState.value.isSending) return
        _uiState.value = _uiState.value.copy(messages = previous)
        rememberConversation()
    }

    fun dismissError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun clearMessages() {
        activeSendId = 0
        val job = sendJob
        sendJob = null
        job?.cancel()
        _uiState.value = _uiState.value.copy(
            messages = emptyList(),
            errorMessage = null,
            isSending = false,
            streamingText = "",
            streamingStatus = null,
            queuedPrompt = null
        )
        stopKeepAlive()
        // Clear means clear: the saved copy goes too, not just the one on screen.
        saveJob?.cancel()
        viewModelScope.launch { transcriptStore.clear() }
    }

    /** Before Retry sends [prompt] again: take off its failed copy; see [withoutFailedPrompt]. */
    fun dropFailedPrompt(prompt: String) {
        if (_uiState.value.isSending) return
        _uiState.value = _uiState.value.copy(messages = withoutFailedPrompt(_uiState.value.messages, prompt))
    }

    fun clearPrompt() {
        _uiState.value = _uiState.value.copy(
            prompt = "",
            attachedImages = emptyList(),
            errorMessage = null
        )
    }

    fun resendLastPrompt() {
        val lastPrompt = _uiState.value.lastSentPrompt
        if (lastPrompt.isNotBlank() && !_uiState.value.isSending) {
            _uiState.value = _uiState.value.copy(prompt = lastPrompt)
            sendPrompt()
        }
    }

    private fun uriToBase64(uri: Uri): String {
        // Read the size first and decode at a fraction of it: a 50 to 200 megapixel photo
        // decoded whole is hundreds of MB, for a picture that is sent at 1024 px.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_IMAGE_DIMENSION) sample *= 2

        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Cannot open image URI")

        return inputStream.use { stream ->
            val originalBitmap = BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: throw IllegalArgumentException("Cannot decode image")

            val resizedBitmap = resizeBitmap(originalBitmap)
            if (resizedBitmap != originalBitmap) {
                originalBitmap.recycle()
            }

            val outputStream = ByteArrayOutputStream()
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)
            resizedBitmap.recycle()

            Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
        }
    }

    private fun resizeBitmap(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        if (width <= MAX_IMAGE_DIMENSION && height <= MAX_IMAGE_DIMENSION) {
            return bitmap
        }

        val ratio = width.toFloat() / height.toFloat()
        val (newWidth, newHeight) = if (width > height) {
            MAX_IMAGE_DIMENSION to (MAX_IMAGE_DIMENSION / ratio).toInt()
        } else {
            (MAX_IMAGE_DIMENSION * ratio).toInt() to MAX_IMAGE_DIMENSION
        }

        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }
}
