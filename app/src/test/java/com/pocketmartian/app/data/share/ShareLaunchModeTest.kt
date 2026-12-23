package com.pocketmartian.app.data.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ShareLaunchModeTest {

    private val android = "http://schemas.android.com/apk/res/android"

    // Unit tests run with the module directory as the working directory.
    private val activities = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(File("src/main/AndroidManifest.xml"))
        .getElementsByTagName("activity")
        .let { nodes -> (0 until nodes.length).map { nodes.item(it) as Element } }

    private fun activity(name: String) = activities.single { it.getAttributeNS(android, "name") == name }

    private fun actionsOf(activity: Element) = activity.getElementsByTagName("action")
        .let { nodes -> (0 until nodes.length).map { (nodes.item(it) as Element).getAttributeNS(android, "name") } }

    /**
     * Shared screenshots vanished when the app was already running: the share started a
     * second MainActivity, and the hidden first one's ChatViewModel took it from the inbox.
     */
    @Test
    fun sharesNeverOpenMainActivityDirectly() {
        assertEquals(listOf("android.intent.action.MAIN"), actionsOf(activity(".MainActivity")))
        val shared = actionsOf(activity(".ShareActivity"))
        assertTrue(shared.toString(), shared.containsAll(
            listOf("android.intent.action.SEND", "android.intent.action.SEND_MULTIPLE", "android.intent.action.PROCESS_TEXT")
        ))
    }

    /** singleTask closed an open camera or picker when the app was reopened by its icon. */
    @Test
    fun reopeningTheAppKeepsWhatIsOpenAboveIt() {
        assertFalse(activity(".MainActivity").getAttributeNS(android, "launchMode") == "singleTask")
    }
}
