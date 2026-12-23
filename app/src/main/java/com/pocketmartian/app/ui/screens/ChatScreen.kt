package com.pocketmartian.app.ui.screens

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilledIconButton
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.foundation.layout.wrapContentWidth
import com.pocketmartian.app.ui.viewmodel.Dictation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.LinearProgressIndicator
import com.pocketmartian.app.ui.viewmodel.UpdateViewModel
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.pocketmartian.app.data.scan.scanDirectory
import java.io.File
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.pocketmartian.app.data.share.formatConversationForShare
import com.pocketmartian.app.data.share.htmlToPlainText
import com.pocketmartian.app.data.share.shareSubject
import com.pocketmartian.app.data.share.startPlainTextShare
import com.pocketmartian.app.ui.viewmodel.AttachedImage
import com.pocketmartian.app.ui.viewmodel.ChatUiMessage
import com.pocketmartian.app.ui.viewmodel.ChatViewModel
import com.pocketmartian.app.ui.viewmodel.MAX_ATTACHED_IMAGES
import com.pocketmartian.app.ui.viewmodel.QueuedPrompt
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.pocketmartian.app.data.repository.GeneratedImages
import com.pocketmartian.app.data.share.saveImageToGallery
import com.pocketmartian.app.data.share.startImageFileShare
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.FilledTonalButton
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import com.pocketmartian.app.data.repository.looksLikeHtml
import com.pocketmartian.app.data.repository.markdownToHtml
import com.pocketmartian.app.data.repository.storedAnswerHtml

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    onNavigateToSettings: () -> Unit,
    onNavigateToDebugLogs: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToVoiceTranslator: () -> Unit = {},
    viewModel: ChatViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val update by updateViewModel.state.collectAsState()

    // A newer build on GitHub? Asked at most once a day, and never in the user's way.
    LaunchedEffect(Unit) { updateViewModel.checkIfDue() }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    // Stable heights for assistant WebViews, keyed by message id. Without this,
    // LazyColumn recycles items at ~0 height and jumps when content re-measures —
    // the main cause of jarring scroll across previous results.
    val webViewHeights = remember { mutableStateMapOf<String, Int>() }

    // Stick to bottom only when the user is already near it (or on first load).
    // If they scroll up to read earlier results, new replies won't yank them down.
    var stickToBottom by remember { mutableStateOf(true) }

    // Whole-screen pinch-to-zoom state (applies to the entire chat content, not just LLM output)
    var screenScale by remember { mutableStateOf(1f) }
    var screenOffset by remember { mutableStateOf(Offset.Zero) }
    var contentSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    // Clamp the pan offset so the scaled content can be moved fully into view
    // (top-left transform origin means valid translation is negative, 0..-(scale-1)*size).
    fun clampOffset(offset: Offset, scale: Float): Offset {
        if (scale <= 1f) return Offset.Zero
        val maxX = (scale - 1f) * contentSize.width
        val maxY = (scale - 1f) * contentSize.height
        return Offset(
            x = offset.x.coerceIn(-maxX, 0f),
            y = offset.y.coerceIn(-maxY, 0f)
        )
    }

    // Asked the first time the microphone is tapped; listening starts once allowed.
    val micPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startDictation()
        } else {
            Toast.makeText(context, "Pocket Martian needs the microphone to take dictation.", Toast.LENGTH_LONG).show()
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.attachImages(uris)
        }
    }

    // Document scanner. The photo is taken by whatever camera app the phone has, via a
    // plain capture intent: no Play services, and no CAMERA permission for this app.
    // Saved across recreation because the camera can push this activity out of memory.
    var pendingCapture by rememberSaveable { mutableStateOf<Uri?>(null) }
    var photoToScan by rememberSaveable { mutableStateOf<Uri?>(null) }
    val documentCamera = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved: Boolean ->
        if (saved) photoToScan = pendingCapture
        pendingCapture = null
    }

    var lensMenuOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()



    // Align a photo that already exists: pictures taken with the full camera app are
    // often far better than a quick capture.
    val existingPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { picked: Uri? ->
        if (picked != null) photoToScan = picked
    }

    fun launchDocumentScan() {
        try {
            val file = File(scanDirectory(context), "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "com.pocketmartian.app.fileprovider", file)
            pendingCapture = uri
            documentCamera.launch(uri)
        } catch (e: Exception) {
            pendingCapture = null
            Toast.makeText(
                context,
                "No camera app available to take the photo.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Image opened full screen from a sent message. Hoisted to the screen root so it
    // can be drawn as a layer over everything (see the root Box below).
    var imageToView by remember { mutableStateOf<Uri?>(null) }
    /** The places map open full screen, and which place to show first. */
    var placesToView by remember { mutableStateOf<PlacesMapRequest?>(null) }

    // The prompt box, focused when a prompt is put back in it to edit.
    val composerFocus = remember { FocusRequester() }

    // Ask for location once when GPS is on and the user sends (then send either way).
    var locationPermissionAsked by remember { mutableStateOf(false) }
    // Set while Android's location question is open. The first Send opens it and the
    // prompt is sent once it is answered; a second tap in the moment before it covered
    // the screen used to send the prompt there and then as well.
    var locationPermissionOpen by remember { mutableStateOf(false) }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        locationPermissionOpen = false
        viewModel.sendPrompt()
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun sendWithOptionalLocationPermission() {
        if (locationPermissionOpen) return
        if (uiState.locationEnabled &&
            !hasLocationPermission() &&
            !locationPermissionAsked
        ) {
            locationPermissionAsked = true
            locationPermissionOpen = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            viewModel.sendPrompt()
        }
    }

    fun shareConversation() {
        val text = formatConversationForShare(uiState.messages.map { it.role to shareableMessageText(it) })
        val first = uiState.messages.firstOrNull { it.role == "user" }?.content
        startPlainTextShare(context, text, "Share conversation", shareSubject(first, "Conversation with Grok"))
    }

    fun resendLastPrompt() {
        val last = uiState.lastSentPrompt
        if (last.isNotBlank() && !uiState.isSending) {
            viewModel.dropFailedPrompt(last)
            viewModel.updatePrompt(last)
            sendWithOptionalLocationPermission()
        }
    }

    /** Clear the chat, with a moment to take it back. */
    fun startNewChat() {
        viewModel.startNewChat()
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Started a new chat",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoNewChat()
        }
    }

    // Track whether the user is near the bottom so we only auto-follow new content
    // when they already are (avoids jarring jumps while browsing earlier results).
    // Sample only when the list is idle — mid-scroll "near bottom" is unreliable,
    // and sampling only on nearBottom changes can miss the idle-after-scroll-up case.
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.isNearBottom() }
            .distinctUntilChanged()
            .collect { (scrolling, nearBottom) ->
                if (!scrolling) {
                    stickToBottom = nearBottom
                }
            }
    }

    // Scroll to the sentinel (true bottom) when new messages arrive / typing toggles,
    // but only if the user is already following the bottom of the list.
    LaunchedEffect(Unit) {
        // Follow mode is re-engaged when a send *begins*, not for as long as one lasts.
        // Reported as "scrolling gets stuck, possibly whilst it's doing a web search":
        // a long answer emits a new token every few milliseconds, and re-engaging on
        // every one of them meant scrolling up was undone before the finger had left
        // the glass. A web search makes it worst because those answers are the longest.
        var wasSending = false
        snapshotFlow {
            // Streamed length is included so the list follows the answer as it grows, and
            // the status so that "Searching the web…" appearing under the text is in view.
            FollowKey(
                uiState.messages.size,
                uiState.isSending,
                uiState.streamingText.length,
                uiState.streamingStatus
            )
        }
            .distinctUntilChanged()
            .filter { it.size > 0 || it.isSending }
            .collect { (size, isSending, _, _) ->
                stickToBottom = followsBottomAfter(stickToBottom, isSending, wasSending)
                wasSending = isSending
                if (!stickToBottom) return@collect
                // Never pull the list out from under a finger that is on it.
                if (listState.isScrollInProgress) return@collect
                // While the reply is still only a status line, pin that line itself.
                // Jumping to the bottom sentinel can leave it above the viewport, which
                // reads as a conversation that has gone blank.
                val target = if (isSending && uiState.streamingText.isBlank()) {
                    size
                } else {
                    size + (if (isSending) 1 else 0)
                }
                // Instant jump: animateScrollToItem fights WebView height growth and
                // feels more jarring when a tall answer lands.
                delay(16)
                // The user may have grabbed the list during that frame.
                if (stickToBottom && !listState.isScrollInProgress) listState.scrollToItem(target)
            }
    }

    // When the last assistant message finishes measuring its WebView height, pin
    // back to the bottom so the newly expanded answer doesn't leave a gap.
    val lastAssistantId = uiState.messages.lastOrNull { it.role == "assistant" }?.id
    val lastAssistantHeight = lastAssistantId?.let { webViewHeights[it] }
    LaunchedEffect(lastAssistantId, lastAssistantHeight, uiState.isSending) {
        if (!stickToBottom || lastAssistantHeight == null || lastAssistantHeight <= 0) return@LaunchedEffect
        if (listState.isScrollInProgress) return@LaunchedEffect
        val sentinelIndex = uiState.messages.size + (if (uiState.isSending) 1 else 0)
        listState.scrollToItem(sentinelIndex)
    }

    // Drop height cache entries for messages that are no longer in the list.
    LaunchedEffect(uiState.messages) {
        if (uiState.messages.isEmpty()) {
            webViewHeights.clear()
        } else {
            val liveIds = uiState.messages.map { it.id }.toSet()
            webViewHeights.keys.retainAll(liveIds)
        }
    }

    // Full-screen layers (scanner, image viewer) are drawn in this Box over the chat
    // rather than in Dialog windows. A Compose Dialog that fills the screen is measured
    // against the whole display while its window starts below the status bar, so the
    // bottom of its content, where buttons live, falls off the edge.
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        // Lifted clear of the composer, which is part of the content rather than a bottom bar.
        snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.padding(bottom = 92.dp)) },
        topBar = {
            TopAppBar(
                title = {
                    Text("Pocket Martian", maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                actions = {
                    // Icons only, all the same size and weight: the bar used to mix words
                    // and an icon, and at large text sizes the words pushed the title off
                    // the edge. Everything used less often lives in the menu.
                    IconButton(onClick = { startNewChat() }, enabled = uiState.messages.isNotEmpty()) {
                        Icon(Icons.Outlined.AddComment, contentDescription = "New chat")
                    }
                    // The lens: scan a document. Up here with Voice, the app's other
                    // capture feature, and well away from the prompt box.
                    val canScan = uiState.attachedImages.size < MAX_ATTACHED_IMAGES
                    // The lens offers both sources openly. Quick capture is convenient, but on
                    // some phones (Pixels among them) it skips the multi-frame processing the
                    // full camera app applies, and in a dim room the result is visibly soft.
                    // A photo from the camera app scans far better, so that route must not be
                    // hidden behind a long-press.
                    Box {
                        IconButton(onClick = { lensMenuOpen = true }, enabled = canScan) {
                            Icon(
                                imageVector = Icons.Outlined.DocumentScanner,
                                contentDescription = "Scan a document"
                            )
                        }
                        DropdownMenu(
                            expanded = lensMenuOpen,
                            onDismissRequest = { lensMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Take a photo")
                                        Text(
                                            "Quick. Use good light or the flash.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                },
                                onClick = {
                                    lensMenuOpen = false
                                    launchDocumentScan()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Choose a photo")
                                        Text(
                                            "Sharpest: shoot it with your camera app first.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                },
                                onClick = {
                                    lensMenuOpen = false
                                    existingPhotoPicker.launch("image/*")
                                }
                            )
                        }
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                    Box {
                        IconButton(onClick = { moreMenuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Voice translator") },
                                leadingIcon = { Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null) },
                                onClick = { moreMenuOpen = false; onNavigateToVoiceTranslator() }
                            )
                            DropdownMenuItem(
                                text = { Text("History") },
                                leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                                onClick = { moreMenuOpen = false; onNavigateToHistory() }
                            )
                            DropdownMenuItem(
                                text = { Text("Share conversation") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                enabled = uiState.messages.isNotEmpty(),
                                onClick = { moreMenuOpen = false; shareConversation() }
                            )
                            DropdownMenuItem(
                                text = { Text("Resend last prompt") },
                                leadingIcon = { Icon(Icons.Outlined.Replay, contentDescription = null) },
                                enabled = uiState.lastSentPrompt.isNotBlank() && !uiState.isSending,
                                onClick = { moreMenuOpen = false; resendLastPrompt() }
                            )
                            if (uiState.prompt.isNotEmpty() || uiState.hasAttachedImages) {
                                DropdownMenuItem(
                                    text = { Text("Clear what I typed") },
                                    leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
                                    onClick = { moreMenuOpen = false; viewModel.clearPrompt() }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Logs") },
                                leadingIcon = { Icon(Icons.Outlined.Timer, contentDescription = null) },
                                onClick = { moreMenuOpen = false; onNavigateToDebugLogs() }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .onSizeChanged { contentSize = it }
                // Two-finger pinch zooms the whole screen. Once zoomed in, a single
                // finger pans the content in any direction (left/right/up/down) so the
                // user can reach everything; at 1x, single-finger gestures pass through
                // to the list for normal scrolling & text selection.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val pointers = event.changes.count { it.pressed }
                            if (pointers >= 2) {
                                // Pinch: zoom around the centroid (the point between the
                                // user's fingers) so the area they're focused on stays put,
                                // instead of always scaling from the top-left corner.
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val oldScale = screenScale
                                val newScale = (oldScale * zoom).coerceIn(1f, 4f)
                                val scaleFactor = newScale / oldScale
                                // Keep the content point under the centroid fixed, then apply pan.
                                val focusedOffset = Offset(
                                    x = centroid.x - scaleFactor * (centroid.x - screenOffset.x),
                                    y = centroid.y - scaleFactor * (centroid.y - screenOffset.y)
                                )
                                screenScale = newScale
                                screenOffset = clampOffset(focusedOffset + pan, newScale)
                                event.changes.forEach { it.consume() }
                            } else if (pointers == 1 && screenScale > 1f) {
                                // Single-finger pan while zoomed in
                                if (pan != Offset.Zero) {
                                    screenOffset = clampOffset(screenOffset + pan, screenScale)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .graphicsLayer {
                    scaleX = screenScale
                    scaleY = screenScale
                    translationX = screenOffset.x
                    translationY = screenOffset.y
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            update.available?.takeIf { update.showBanner }?.let { available ->
                UpdateBanner(
                    version = available.versionName,
                    downloadProgress = update.downloadProgress,
                    message = update.message,
                    onInstall = updateViewModel::downloadAndInstall,
                    onDismiss = updateViewModel::dismissBanner
                )
            }

            if (uiState.messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Ask Grok anything", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Type or speak, attach a photo, or scan a document.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.messages, key = { it.id }) { message ->
                            MessageItem(
                                message = message,
                                showCost = uiState.showCost,
                                responseFormat = uiState.responseFormat,
                                fontSize = uiState.fontSize,
                                cachedWebViewHeightPx = webViewHeights[message.id] ?: 0,
                                onWebViewHeight = { h ->
                                    if (h > 0 && webViewHeights[message.id] != h) {
                                        webViewHeights[message.id] = h
                                    }
                                },
                                onOpenImage = { imageToView = it },
                                onOpenPlaces = { placesToView = it },
                                onEditPrompt = { text ->
                                    viewModel.updatePrompt(text)
                                    composerFocus.requestFocus()
                                },
                                onShare = { msg ->
                                    // The question this answer replied to, for the subject line.
                                    val index = uiState.messages.indexOfFirst { it.id == msg.id }
                                    val question = uiState.messages.take(index.coerceAtLeast(0))
                                        .lastOrNull { it.role == "user" }?.content
                                    startPlainTextShare(
                                        context,
                                        shareableMessageText(msg),
                                        "Share response",
                                        shareSubject(question)
                                    )
                                }
                            )
                        }
                        if (uiState.isSending) {
                            item {
                                StreamingReply(
                                    status = uiState.streamingStatus,
                                    text = uiState.streamingText,
                                    responseFormat = uiState.responseFormat,
                                    fontSize = uiState.fontSize
                                )
                            }
                        }
                        // Sentinel: always the last item so scrollToItem(sentinelIndex) reaches
                        // the true bottom regardless of how tall the last message is.
                        item(key = "bottom") { Spacer(Modifier.height(1.dp)) }
                    }
                }
            }

            uiState.errorMessage?.let { error ->
                ErrorCard(
                    message = error,
                    // Retry is what Resend was mostly for, so it sits where it is needed.
                    canRetry = uiState.lastSentPrompt.isNotBlank() && !uiState.isSending &&
                        uiState.prompt.isBlank(),
                    onRetry = { resendLastPrompt() },
                    onDismiss = viewModel::dismissError
                )
            }

            uiState.queuedPrompt?.let { queued ->
                QueuedPromptRow(
                    queued = queued,
                    onCancel = viewModel::clearQueuedPrompt
                )
            }

            // Multi-image attachment previews
            if (uiState.attachedImages.isNotEmpty()) {
                AttachedImagesRow(
                    images = uiState.attachedImages,
                    onRemove = viewModel::removeImage
                )
            }

            if (uiState.dictation != Dictation.IDLE) {
                DictationRow(
                    state = uiState.dictation,
                    seconds = uiState.dictationSeconds,
                    onFinish = viewModel::finishDictation,
                    onCancel = viewModel::cancelDictation
                )
            }

            // The composer: one rounded field holding attach and the microphone, and one
            // round button beside it that sends, queues or stops. It replaces a row of five
            // text buttons under the field (History, Share, Copy, Resend, Clear) that clipped
            // at large text sizes and sat greyed out most of the time; those now live in the
            // top bar's menu, on each message, or, for Resend, on the error that needs it.
            // The prompt stays editable while a reply is arriving, to draft the next one.
            val canAttach = uiState.attachedImages.size < MAX_ATTACHED_IMAGES
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextField(
                    value = uiState.prompt,
                    onValueChange = viewModel::updatePrompt,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(composerFocus),
                    placeholder = {
                        Text(
                            when {
                                uiState.queuedPrompt != null -> "Next prompt (1 queued)"
                                uiState.isSending -> "Type the next prompt\u2026"
                                else -> "Ask Grok\u2026"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    minLines = 1,
                    maxLines = 6,
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    leadingIcon = {
                        IconButton(onClick = { imagePicker.launch("image/*") }, enabled = canAttach) {
                            Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = "Attach images")
                        }
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                        // Clear the text, without opening the menu. Attached pictures stay:
                        // each has its own remove button.
                        if (uiState.prompt.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updatePrompt("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear prompt")
                            }
                        }
                        DictationButton(
                            state = uiState.dictation,
                            onStart = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) viewModel.startDictation()
                                else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onFinish = viewModel::finishDictation
                        )
                        }
                    }
                )
                SendButton(
                    isSending = uiState.isSending,
                    canSend = uiState.canSend,
                    onSend = { sendWithOptionalLocationPermission() },
                    onStop = viewModel::cancelSend
                )
            }
        }
    }

    imageToView?.let { uri ->
        ImageViewerOverlay(uri = uri, onDismiss = { imageToView = null })
    }

    placesToView?.let { request ->
        PlacesMapOverlay(request = request, onDismiss = { placesToView = null })
    }

    photoToScan?.let { photo ->
        DocumentScanOverlay(
            photoUri = photo,
            onDismiss = { photoToScan = null },
            onScanned = { page ->
                viewModel.attachScannedPage(page)
                photoToScan = null
            }
        )
    }
    } // root Box
}

/** A prompt waiting for the current reply to finish, with a way to take it back. */
@Composable
private fun QueuedPromptRow(
    queued: QueuedPrompt,
    onCancel: () -> Unit
) {
    val label = when {
        queued.text.isNotBlank() -> queued.text
        queued.images.size == 1 -> "1 image"
        else -> "${queued.images.size} images"
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Queued: $label",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onCancel) {
            Text("Cancel")
        }
    }
}

@Composable
private fun AttachedImagesRow(
    images: List<AttachedImage>,
    onRemove: (Uri) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (images.size == 1) "1 image attached" else "${images.size} images attached",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(images, key = { it.uri.toString() }) { image ->
                Card(shape = RoundedCornerShape(8.dp)) {
                    Box {
                        AsyncImage(
                            model = image.uri,
                            contentDescription = "Attached image",
                            modifier = Modifier
                                .size(96.dp)
                                .padding(0.dp),
                            contentScale = ContentScale.Crop
                        )
                        IconButton(
                            onClick = { onRemove(image.uri) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove image",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The in-flight reply: what the model is doing, then its words as they arrive.
 *
 * Rendered as plain text rather than the WebView used for finished answers. A WebView
 * reloads on every content change, which would flash and re-measure many times a
 * second; HTML tags are stripped so a half-written tag never shows.
 */
@Composable
private fun StreamingReply(
    status: String?,
    text: String,
    responseFormat: String,
    fontSize: Float
) {
    if (text.isBlank()) {
        Column {
            status?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            TypingIndicator()
        }
        return
    }

    // Only HTML is converted for the preview; Markdown (and plain text) keeps its line breaks,
    // which turning it into HTML would collapse into one run-on paragraph.
    val preview = if (responseFormat == "markdown" || !looksLikeHtml(text)) text else htmlToPlainText(text)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Grok",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = preview,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = fontSize.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
        // Grok often writes a line ("Checking current rates…") and then searches. With
        // only the text shown, the wait that followed looked like a frozen screen.
        status?.let {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.width(8.dp))
                TypingIndicator(showName = false)
            }
        }
    }
}

@Composable
private fun TypingIndicator(showName: Boolean = true) {
    val infiniteTransition = rememberInfiniteTransition(label = "typing")

    val alpha1 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val alpha2 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val alpha3 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showName) {
            Text(
                text = "Grok",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(8.dp)
                .alpha(alpha1)
        ) {}
        Spacer(modifier = Modifier.width(4.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(8.dp)
                .alpha(alpha2)
        ) {}
        Spacer(modifier = Modifier.width(4.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(8.dp)
                .alpha(alpha3)
        ) {}
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageItem(
    message: ChatUiMessage,
    showCost: Boolean,
    responseFormat: String,
    fontSize: Float,
    cachedWebViewHeightPx: Int = 0,
    onWebViewHeight: (Int) -> Unit = {},
    onOpenImage: (Uri) -> Unit = {},
    onOpenPlaces: (PlacesMapRequest) -> Unit = {},
    onShare: ((ChatUiMessage) -> Unit)? = null,
    /** Put a prompt back in the prompt box, to change and send again. */
    onEditPrompt: (String) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    if (message.role != "assistant") {
        // Your messages: a bubble on the right, so the conversation reads at a glance.
        // Hold one to copy it.
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            if (message.hasImage) {
                SentImagesRow(uris = message.imageUris, onOpen = onOpenImage)
            }
            if (!message.isImageOnly || message.imageUris.isEmpty()) {
                // Compose Text layouts the full string on the main thread. Cap display so a
                // huge paste cannot ANR the same way debug-log bodies used to.
                val display = if (message.content.length > 20_000) {
                    message.content.take(20_000) + "\u2026"
                } else {
                    message.content
                }
                // Hold for Edit and Copy. Copying alone left the prompt to be pasted back,
                // and Android's clipboard preview sits over the prompt box for a few seconds
                // after a copy, catching the very tap meant to paste.
                var menuOpen by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .wrapContentWidth(Alignment.End)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
                        modifier = Modifier.combinedClickable(
                            onClick = {},
                            onLongClick = { menuOpen = true },
                            onLongClickLabel = "Edit or copy prompt"
                        )
                    ) {
                        Text(
                            text = display,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = fontSize.sp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (!message.isImageOnly) {
                            DropdownMenuItem(
                                text = { Text("Edit") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onEditPrompt(message.content)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Copy") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                clipboard.setText(AnnotatedString(message.content))
                                showCopied(context, "Prompt copied")
                            }
                        )
                    }
                }
            }
        }
        return
    }

    // Grok's answers: full width, with what they came from above and what you can do
    // with them below, as icons of one size rather than a share icon beside a word.
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message.model
                    ?.replaceFirstChar { it.uppercaseChar() }
                    ?.replace("-", " ")
                    ?: "Grok",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (message.usedWebSearch) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "Web search",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        if (message.hasImage) {
            MadeImages(uris = message.imageUris, onOpen = onOpenImage)
        }
        // A picture can be the whole answer, with no words to lay out.
        if (message.content.isNotBlank()) {
            val htmlContent = if (responseFormat == "markdown") {
                markdownToHtml(message.content)
            } else {
                // Answers saved before Markdown replies were converted show properly too.
                storedAnswerHtml(message.content)
            }
            HtmlContent(
                html = htmlContent,
                fontSize = fontSize,
                cachedHeightPx = cachedWebViewHeightPx,
                onHeightMeasured = onWebViewHeight
            )
        }
        message.placeMaps.forEach { shown ->
            PlacesCard(result = shown.places, mapUri = shown.image, onOpenMap = onOpenPlaces)
        }
        SourcesList(urls = message.citations)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    // Strip any HTML tags so the clipboard receives clean plain text
                    clipboard.setText(AnnotatedString(htmlToPlainText(message.content)))
                    showCopied(context, "Response copied")
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Outlined.ContentCopy,
                    contentDescription = "Copy response",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { onShare?.invoke(message) }, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Default.Share,
                    contentDescription = "Share response",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (message.hasImage) {
                val scope = rememberCoroutineScope()
                IconButton(
                    onClick = { scope.launch { saveMadeImages(context, message.imageUris) } },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        Icons.Outlined.Download,
                        contentDescription = if (message.imageCount == 1) "Save picture to gallery" else "Save pictures to gallery",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (showCost && message.costInfo != null) {
                Text(
                    text = message.costInfo.formatted(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

/**
 * Say that something was copied, where Android doesn't: from Android 13 the system shows
 * its own preview of the clipboard, and a second message on top of it is noise.
 */
private fun showCopied(context: Context, message: String) {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}

/** What the chat list follows the bottom for: see the scroll-follow effect in ChatScreen. */
private data class FollowKey(val size: Int, val isSending: Boolean, val streamedLength: Int, val status: String?)

/** Sends, or while a reply is arriving, queues what was typed or stops the reply. */
@Composable
private fun SendButton(isSending: Boolean, canSend: Boolean, onSend: () -> Unit, onStop: () -> Unit) {
    val stop = isSending && !canSend
    FilledIconButton(
        onClick = if (stop) onStop else onSend,
        enabled = stop || canSend,
        modifier = Modifier.size(56.dp),
        colors = if (stop) {
            IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        } else {
            IconButtonDefaults.filledIconButtonColors()
        }
    ) {
        when {
            stop -> Icon(Icons.Default.Stop, contentDescription = "Stop the reply")
            isSending -> Icon(Icons.AutoMirrored.Filled.ScheduleSend, contentDescription = "Queue this prompt")
            else -> Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
        }
    }
}

/** What went wrong, with Retry where retrying makes sense, and a way to put it away. */
@Composable
private fun ErrorCard(message: String, canRetry: Boolean, onRetry: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, top = 10.dp, end = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(top = 2.dp),
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                }
            }
            if (canRetry) {
                TextButton(onClick = onRetry) {
                    Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry")
                }
            } else {
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

/**
 * Thumbnails of the images sent with a prompt, so they stay visible in the transcript
 * instead of collapsing to a placeholder icon once the composer strip is cleared.
 */
@Composable
private fun SentImagesRow(
    uris: List<Uri>,
    onOpen: (Uri) -> Unit
) {
    if (uris.isEmpty()) return

    val fallback = rememberVectorPainter(Icons.Outlined.Image)
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp)
    ) {
        itemsIndexed(uris) { index, uri ->
            Card(shape = RoundedCornerShape(8.dp)) {
                AsyncImage(
                    model = uri,
                    contentDescription = if (uris.size == 1) {
                        "Attached image, tap to view"
                    } else {
                        "Attached image ${index + 1} of ${uris.size}, tap to view"
                    },
                    contentScale = ContentScale.Crop,
                    error = fallback,
                    fallback = fallback,
                    modifier = Modifier
                        .size(88.dp)
                        .clickable { onOpen(uri) }
                )
            }
        }
    }
}

/**
 * Pictures Grok made: as wide as the answer and as tall as they need, up to most of a
 * screen, so they are seen rather than hinted at by a thumbnail. Tap one to zoom.
 */
@Composable
private fun MadeImages(uris: List<Uri>, onOpen: (Uri) -> Unit) {
    val fallback = rememberVectorPainter(Icons.Outlined.Image)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
    ) {
        uris.forEachIndexed { index, uri ->
            AsyncImage(
                model = uri,
                contentDescription = if (uris.size == 1) {
                    "Picture Grok made, tap to view"
                } else {
                    "Picture ${index + 1} of ${uris.size} Grok made, tap to view"
                },
                contentScale = ContentScale.Fit,
                error = fallback,
                fallback = fallback,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpen(uri) }
            )
        }
    }
}

/** Copy pictures Grok made into the gallery, and say how it went. */
private suspend fun saveMadeImages(context: android.content.Context, uris: List<Uri>) {
    val message = withContext(Dispatchers.IO) {
        try {
            var place = ""
            uris.mapNotNull { it.path }.forEach { place = saveImageToGallery(context, java.io.File(it)) }
            if (uris.size == 1) "Saved to your gallery, in $place." else "Saved ${uris.size} pictures to your gallery, in $place."
        } catch (e: Throwable) {
            "Couldn't save to the gallery: ${e.message ?: e.javaClass.simpleName}"
        }
    }
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

/** Full-screen image viewer: pinch to zoom, drag to pan, tap to close. */
@Composable
private fun ImageViewerOverlay(uri: Uri, onDismiss: () -> Unit) {
    var scale by remember(uri) { mutableFloatStateOf(1f) }
    var offset by remember(uri) { mutableStateOf(Offset.Zero) }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 6f)
                    scale = newScale
                    // Panning only means anything while zoomed in.
                    offset = if (newScale <= 1f) Offset.Zero else offset + pan
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        // Tapping while zoomed would close by accident; reset instead.
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            onDismiss()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        val fallback = rememberVectorPainter(Icons.Outlined.Image)
        AsyncImage(
            model = uri,
            contentDescription = "Attached image",
            contentScale = ContentScale.Fit,
            error = fallback,
            fallback = fallback,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.TopEnd)
                // Clear of the status bar, where it used to sit over the clock and battery.
                .statusBarsPadding()
                .padding(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close image",
                tint = Color.White
            )
        }
        // A picture Grok made exists only in the app until it is saved or sent.
        val context = LocalContext.current
        val made = remember(uri) {
            uri.path?.takeIf { uri.scheme == "file" && GeneratedImages.isGenerated(context, it) }?.let { java.io.File(it) }
        }
        if (made != null) {
            val scope = rememberCoroutineScope()
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                FilledTonalButton(onClick = { scope.launch { saveMadeImages(context, listOf(uri)) } }) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save")
                }
                FilledTonalButton(onClick = {
                    try {
                        startImageFileShare(context, made, "Share picture")
                    } catch (_: Exception) {
                        Toast.makeText(context, "No app available to share to.", Toast.LENGTH_LONG).show()
                    }
                }) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun SourcesList(urls: List<String>) {
    if (urls.isEmpty()) return

    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uniqueUrls = urls.filter { it.isNotBlank() }.distinct()
    if (uniqueUrls.isEmpty()) return

    // Chips with the site's name, numbered as the answer cites them ([1], [2] ...). A
    // list of full addresses took more room than many answers, and twelve was not rare.
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Sources",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "  \u00B7  hold to copy",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            uniqueUrls.forEachIndexed { index, url ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.combinedClickable(
                        onClick = {
                            try {
                                uriHandler.openUri(url)
                            } catch (_: Exception) {
                                Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onClickLabel = "Open $url",
                        onLongClick = {
                            clipboard.setText(AnnotatedString(url))
                            showCopied(context, "Link copied")
                        },
                        onLongClickLabel = "Copy link"
                    )
                ) {
                    Text(
                        text = "${index + 1} \u00B7 ${siteName(url)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

/** "en.wikipedia.org" for a link to a Wikipedia page: enough to know where it goes. */
internal fun siteName(url: String): String =
    runCatching { java.net.URI(url.trim()).host }.getOrNull()
        ?.removePrefix("www.")
        ?.takeIf { it.isNotBlank() }
        ?: url.removePrefix("https://").removePrefix("http://").substringBefore('/').ifBlank { url }

private fun shareableMessageText(message: ChatUiMessage): String {
    val body = htmlToPlainText(message.content)
    val sources = message.citations.filter { it.isNotBlank() }.distinct()
    return if (sources.isEmpty()) {
        body
    } else {
        body + "\n\nSources:\n" + sources.joinToString("\n")
    }
}

@Composable
private fun HtmlContent(
    html: String,
    fontSize: Float = 14f,
    cachedHeightPx: Int = 0,
    onHeightMeasured: (Int) -> Unit = {}
) {
    // Transparent: the answer sits on the page, not on a lighter block of its own.
    val bgColor = Color.Transparent
    val textColor = MaterialTheme.colorScheme.onSurface
    val linkColor = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val fullHtml = """
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, minimum-scale=1.0, maximum-scale=5.0, user-scalable=yes">
            <style>
                body {
                    margin: 0;
                    padding: 8px 0;
                    font-family: sans-serif;
                    font-size: ${fontSize}px;
                    line-height: 1.5;
                    color: ${colorToHex(textColor)};
                    background-color: transparent;
                    word-wrap: break-word;
                    overflow-wrap: break-word;
                    max-width: 100%;
                    overflow-x: hidden;
                    -webkit-user-select: text;
                    user-select: text;
                    -webkit-touch-callout: default;
                }
                a { color: ${colorToHex(linkColor)}; }
                img { max-width: 100%; height: auto; }
                pre {
                    background: rgba(128,128,128,0.15);
                    padding: 8px;
                    border-radius: 4px;
                    overflow-x: auto;
                    white-space: pre-wrap;
                    word-break: break-all;
                }
                code {
                    font-family: monospace;
                    background: rgba(128,128,128,0.15);
                    padding: 2px 4px;
                    border-radius: 3px;
                    word-break: break-all;
                }
                blockquote {
                    border-left: 3px solid ${colorToHex(linkColor)};
                    margin: 8px 0;
                    padding-left: 12px;
                    opacity: 0.7;
                }
                table {
                    border-collapse: collapse;
                    width: 100%;
                    max-width: 100%;
                    overflow-x: auto;
                    display: block;
                    word-break: normal;
                }
                th, td {
                    border: 1px solid rgba(128,128,128,0.3);
                    padding: 6px 8px;
                    text-align: left;
                    white-space: normal;
                    word-wrap: break-word;
                }
                th {
                    background: rgba(128,128,128,0.15);
                    font-weight: bold;
                }
                tr:nth-child(even) {
                    background: rgba(128,128,128,0.05);
                }
            </style>
        </head>
        <body>$html</body>
        </html>
    """.trimIndent()

    // Tracks the last HTML string we actually loaded so the update lambda can skip
    // unnecessary reloads (a reload causes the WebView to flash/re-measure its height,
    // which is the main cause of jumpy scrolling when recompositions happen).
    val lastLoadedHtml = remember { arrayOfNulls<String>(1) }
    // Prefer the cached height from the parent so recycled list items keep a stable
    // size while the WebView reloads; fall back to live measurement.
    var measuredHeightPx by remember { mutableIntStateOf(cachedHeightPx) }
    LaunchedEffect(cachedHeightPx) {
        if (cachedHeightPx > 0 && cachedHeightPx != measuredHeightPx) {
            measuredHeightPx = cachedHeightPx
        }
    }
    val onHeightMeasuredState = rememberUpdatedState(onHeightMeasured)
    // Set when the page reported more than can be laid out; see MAX_ANSWER_HEIGHT_PX.
    var cutShort by remember { mutableStateOf(false) }

    /** Take a height reading from the page, never more than Compose can lay out. */
    fun acceptHeight(view: WebView, measuredPx: Int) {
        if (measuredPx <= 0) return
        val screenDensity = view.resources.displayMetrics.density
        @Suppress("DEPRECATION") val scale = view.scale
        // Laid out with no width, every word is a line of its own and the reading is
        // nonsense; the view measures again once it has its width. A page laid out like
        // that is also zoomed out, and keeps the zoom for a moment after the width arrives:
        // seen on a phone, a 900-character answer read as 34,437 px (content 14,128 css px
        // at scale 0.61, not 2.44). Taken as the height, it left fifteen screens of blank
        // under a few lines, and stuck, because a page never reports itself shorter than
        // its view. So a reading counts only at the screen's own scale.
        val stale = view.width <= 0 || abs(scale - screenDensity) > screenDensity * 0.01f
        // The page reports its height in whole CSS pixels, rounded up from its view's, so
        // each new height read one or two pixels taller than the last, for ever: the
        // answer crept, and every creep pulled the chat back to the bottom under a finger
        // scrolling up. A change smaller than one CSS pixel is that rounding, not content.
        val creep = measuredHeightPx > 0 && abs(measuredPx - measuredHeightPx) <= ceil(screenDensity).toInt() + 1
        // Numbers only, never the text: what each reading was and what the view was at the
        // time, so a blank or vanishing answer on a phone can be traced from its system log.
        if (measuredPx != measuredHeightPx && !creep) {
            android.util.Log.i(
                "AnswerHeight",
                "reading $measuredPx px (was $measuredHeightPx) view ${view.width}x${view.height} " +
                    "content ${view.contentHeight} css px scale $scale density $screenDensity " +
                    "html ${html.length} chars${if (stale) " ignored: not laid out at screen scale" else ""}"
            )
        }
        if (stale || creep) return
        if (measuredPx > MAX_ANSWER_HEIGHT_PX) {
            // Recorded so that a recurrence says what produced it; the cause is not known.
            android.util.Log.w(
                "HtmlContent",
                "Answer height $measuredPx px exceeds $MAX_ANSWER_HEIGHT_PX: contentHeight=${view.contentHeight} css px, " +
                    "view ${view.width}x${view.height}, density ${view.resources.displayMetrics.density}, " +
                    "html ${html.length} chars"
            )
            cutShort = true
        }
        val safe = answerViewHeight(measuredPx)
        measuredHeightPx = safe
        onHeightMeasuredState.value(safe)
    }

    val heightModifier = if (measuredHeightPx > 0) {
        // Cached heights pass through the same cap as fresh ones.
        Modifier.height(with(density) { answerViewHeight(measuredHeightPx).toDp() })
    } else {
        // Placeholder until first measure so the item doesn't claim the whole viewport.
        Modifier.height(1.dp)
    }

    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .then(heightModifier)
            .nestedScroll(rememberNestedScrollInteropConnection()),
        factory = { context ->
            NonScrollingWebView(context).apply {
                // An answer that lands while the app is in the background is loaded by a
                // view that is not drawn, and the page is not laid out until it is: every
                // reading in the moments after loading was zero, the view stayed one pixel
                // tall, and the answer was missing from the chat (though whole in History).
                // So measure again whenever the view is shown or changes width.
                onMayHaveResized = { measureContentHeight { h -> acceptHeight(this, h) } }
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                settings.javaScriptEnabled = false
                isNestedScrollingEnabled = true
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                overScrollMode = android.view.View.OVER_SCROLL_NEVER
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest
                    ): Boolean = openExternally(context, request.url)

                    override fun onPageFinished(view: WebView, url: String?) {
                        view.measureContentHeight { h -> acceptHeight(view, h) }
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        if (newProgress == 100 && view != null) {
                            view.measureContentHeight { h -> acceptHeight(view, h) }
                        }
                    }
                }
                settings.setSupportZoom(false)
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                // Drawn at its natural size, never zoomed out to fit something wide: the
                // height read back from the page assumes that scale, and a zoomed-out page is
                // shorter on screen than the space kept for it, leaving a blank stretch. Wide
                // tables scroll sideways inside the answer instead (see the CSS above).
                settings.useWideViewPort = false
                settings.loadWithOverviewMode = false
                isLongClickable = true
                // Hold a link to copy its URL (tap still opens via shouldOverrideUrlLoading).
                setOnLongClickListener { view ->
                    val webView = view as WebView
                    val result = webView.hitTestResult
                    val url = when (result.type) {
                        WebView.HitTestResult.SRC_ANCHOR_TYPE,
                        WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> result.extra
                        else -> null
                    }
                    if (!url.isNullOrBlank()) {
                        copyTextToClipboard(context, url, label = "link")
                        showCopied(context, "Link copied")
                        true
                    } else {
                        false
                    }
                }
                lastLoadedHtml[0] = fullHtml
                loadDataWithBaseURL(null, fullHtml, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            // Only reload when content actually changed (font size, theme, message content).
            if (lastLoadedHtml[0] != fullHtml) {
                lastLoadedHtml[0] = fullHtml
                webView.loadDataWithBaseURL(null, fullHtml, "text/html", "UTF-8", null)
            }
        },
        // Each answer has its own WebView, and one left undestroyed keeps its renderer
        // memory after it scrolls away or the chat is cleared.
        onRelease = { webView ->
            (webView as? NonScrollingWebView)?.onMayHaveResized = null
            webView.destroy()
        }
    )
    if (cutShort) {
        Text(
            "This answer is too long to show in full here. Its Copy and Share buttons have all of it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

/** When to read an answer's height again after it loads or is shown, in milliseconds. */
private val MEASURE_RETRY_DELAYS_MS = longArrayOf(50, 150, 400, 1_000, 2_500)

/**
 * Measure the laid-out HTML content height in device pixels using
 * [WebView.getContentHeight] (CSS px × density). Retries over a few seconds
 * ([MEASURE_RETRY_DELAYS_MS]) because contentHeight lags [WebViewClient.onPageFinished].
 */
private fun WebView.measureContentHeight(onResult: (Int) -> Unit) {
    val density = resources.displayMetrics.density
    fun currentHeightPx(): Int =
        if (contentHeight > 0) ceil(contentHeight * density).toInt() else 0

    fun report() {
        val h = currentHeightPx()
        if (h > 0) onResult(h)
    }

    post {
        report()
        // contentHeight settles some frames after onPageFinished, and on a slow or busy
        // phone not within the first fraction of a second, so keep looking for a while.
        for (delayMs in MEASURE_RETRY_DELAYS_MS) postDelayed({ report() }, delayMs)
    }
}

/** The microphone in the prompt box: tap to speak, tap again to turn it into text. */
@Composable
private fun DictationButton(state: Dictation, onStart: () -> Unit, onFinish: () -> Unit) {
    when (state) {
        Dictation.IDLE -> IconButton(onClick = onStart) {
            Icon(Icons.Default.Mic, contentDescription = "Speak your prompt")
        }
        Dictation.LISTENING -> IconButton(onClick = onFinish) {
            Icon(
                Icons.Default.Stop,
                contentDescription = "Stop and convert to text",
                tint = MaterialTheme.colorScheme.error
            )
        }
        Dictation.TRANSCRIBING -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        }
    }
}

/** "Listening 0:07" with Done and Cancel, or "Turning speech into text…". */
@Composable
private fun DictationRow(state: Dictation, seconds: Int, onFinish: () -> Unit, onCancel: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (state == Dictation.LISTENING) {
                "\u25CF Listening %d:%02d".format(seconds / 60, seconds % 60)
            } else {
                "Turning speech into text\u2026"
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (state == Dictation.LISTENING) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
            modifier = Modifier.weight(1f)
        )
        if (state == Dictation.LISTENING) {
            TextButton(onClick = onCancel) { Text("Cancel") }
            TextButton(onClick = onFinish) { Text("Done") }
        }
    }
}

/** "Version x is available", with Install and a way to say not now. */
@Composable
private fun UpdateBanner(
    version: String,
    downloadProgress: Float?,
    message: String?,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Pocket Martian $version is available",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss, enabled = downloadProgress == null) { Text("Not now") }
                TextButton(onClick = onInstall, enabled = downloadProgress == null) { Text("Install") }
            }
            downloadProgress?.let { progress ->
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
            // Only the lines that need the user: allowing installs, or a failed download.
            message?.takeIf { downloadProgress == null && (it.startsWith("Allow") || it.startsWith("Download failed")) }
                ?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
        }
    }
}

/** True when the last list item is visible (or the list is empty / not laid out yet). */
private fun LazyListState.isNearBottom(): Boolean {
    val info = layoutInfo
    val total = info.totalItemsCount
    if (total == 0) return true
    val lastVisible = info.visibleItemsInfo.lastOrNull() ?: return true
    // "Near bottom" = last item is on screen, or within ~1 item of the end.
    return lastVisible.index >= total - 2
}

/**
 * WebView that never scrolls internally on the Y axis so the surrounding LazyColumn
 * owns all vertical scrolling. This ensures the WebView's scrollY stays 0, which
 * means tap coordinates always map correctly to content positions (no offset) and
 * upward swipes are immediately passed to the list instead of draining internal scroll.
 * Sources are now native Compose rows, so there is no link hit-test concern.
 */
private class NonScrollingWebView(context: android.content.Context) : WebView(context) {
    /** Called when the page's height may have become readable or changed: see HtmlContent. */
    var onMayHaveResized: (() -> Unit)? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && w != oldw) onMayHaveResized?.invoke()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == android.view.View.VISIBLE) onMayHaveResized?.invoke()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) onMayHaveResized?.invoke()
    }

    override fun scrollTo(x: Int, y: Int) = super.scrollTo(x, 0)
    override fun scrollBy(x: Int, y: Int) = super.scrollBy(x, 0)
    override fun onOverScrolled(scrollX: Int, scrollY: Int, clampedX: Boolean, clampedY: Boolean) =
        super.onOverScrolled(scrollX, 0, clampedX, false)
}

private fun openExternally(context: android.content.Context, uri: Uri): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
        true
    }
}

private fun copyTextToClipboard(context: Context, text: String, label: String = "text") {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun colorToHex(color: androidx.compose.ui.graphics.Color): String {
    val r = (color.red * 255).toInt()
    val g = (color.green * 255).toInt()
    val b = (color.blue * 255).toInt()
    return String.format("#%02X%02X%02X", r, g, b)
}
