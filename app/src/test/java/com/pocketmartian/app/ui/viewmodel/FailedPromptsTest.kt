package com.pocketmartian.app.ui.viewmodel

import org.junit.Assert.assertFalse
import com.pocketmartian.app.data.places.PlacesResult
import com.pocketmartian.app.data.places.PlaceOrigin
import com.pocketmartian.app.data.places.Place
import com.pocketmartian.app.data.model.Usage
import com.pocketmartian.app.data.local.StoredPlacesMap
import com.pocketmartian.app.data.local.StoredMessage
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FailedPromptsTest {

    private fun user(text: String) = ChatUiMessage(role = "user", content = text)
    private fun grok(text: String) = ChatUiMessage(role = "assistant", content = text)

    @Test
    fun `a prompt that never got an answer is not sent to Grok again`() {
        // The Aurora Store question failed; the 7-Eleven one came next and was answered.
        val messages = listOf(
            user("Can I add this to Aurora Store?"),
            user("Show me closest 7-11"),
            grok("The nearest 7-Eleven is pin 1.")
        )
        assertEquals(listOf("Show me closest 7-11", "The nearest 7-Eleven is pin 1."), trimHistory(messages).map { it.content })
    }

    @Test
    fun `a failed prompt at the end is left out too`() {
        val messages = listOf(user("q1"), grok("a1"), user("q2 that failed"))
        assertEquals(listOf("q1", "a1"), withoutUnanswered(messages).map { it.content })
    }

    @Test
    fun `retry replaces the failed prompt instead of adding a copy`() {
        val prompt = "Can you determine an algorithm which created these?"
        val messages = listOf(user("q1"), grok("a1"), user(prompt))
        assertEquals(listOf("q1", "a1"), withoutFailedPrompt(messages, prompt).map { it.content })
        // Answered, or a different prompt: nothing is taken off.
        assertEquals(4, withoutFailedPrompt(messages + grok("a2"), prompt).size)
        assertEquals(3, withoutFailedPrompt(messages, "something else").size)
    }

    @Test
    fun `a failed prompt with pictures stays, since retry would not resend them`() {
        val withPicture = ChatUiMessage(role = "user", content = "what is this?", imageUris = listOf(Uri.EMPTY))
        assertEquals(1, withoutFailedPrompt(listOf(withPicture), "what is this?").size)
    }

    @Test
    fun `an answer cut off by a dropped connection says so`() {
        val md = incompleteAnswer("The first half", "markdown")
        assertTrue(md, md.startsWith("The first half"))
        assertTrue(md, md.contains("this answer is incomplete"))
        val html = incompleteAnswer("The first half", "html")
        assertTrue(html, html.endsWith("<p><em>The connection dropped here, so this answer is incomplete.</em></p>"))
    }

    @Test
    fun `the note is not swallowed by a link cut off half-way`() {
        val html = incompleteAnswer("<p>See <a href=\"https://www.exam", "html")
        assertFalse(html, html.contains("https://www.exam"))
        assertTrue(html, html.contains("this answer is incomplete"))
        // A finished tag, and a plain less-than sign, stay.
        assertTrue(incompleteAnswer("<p>if a < b then <strong>stop</strong>", "html").contains("a < b then <strong>stop</strong>"))
    }

    @Test
    fun `only the rounds served at priority cost double`() {
        val all = Usage(prompt_tokens = 3_000_000, completion_tokens = 1_000_000, total_tokens = 4_000_000)
        val atPriority = Usage(prompt_tokens = 1_000_000, completion_tokens = 0, total_tokens = 1_000_000)
        assertEquals(12.0, tokenCostUsd(all, null, 2.0 to 6.0), 1e-9)
        assertEquals(14.0, tokenCostUsd(all, atPriority, 2.0 to 6.0), 1e-9)
        assertEquals(24.0, tokenCostUsd(all, all, 2.0 to 6.0), 1e-9)
    }

    @Test
    fun `places saved by earlier versions are still found`() {
        val places = PlacesResult("7-Eleven", PlaceOrigin(1.0, 2.0), listOf(Place(1, "7-Eleven", 1.0, 2.0, 5)))
        val old = StoredMessage(id = "a", role = "assistant", content = "", places = places, placesMap = "file:///m.png")
        assertEquals(listOf(StoredPlacesMap(places, "file:///m.png")), old.storedPlaceMaps())
        val new = StoredMessage(id = "b", role = "assistant", content = "", placeMaps = listOf(StoredPlacesMap(places), StoredPlacesMap(places)))
        assertEquals(2, new.storedPlaceMaps().size)
        assertEquals(0, StoredMessage(id = "c", role = "user", content = "").storedPlaceMaps().size)
    }
}
