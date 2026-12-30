package com.yh.fridgesoksok

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The door other apps have into this one: pictures only, through one screen that never stays in a task. */
class ShareManifestTest {

    private val activities = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        // Gradle runs unit tests from the app module directory
        .parse(File("src/main/AndroidManifest.xml"))
        .getElementsByTagName("activity").elements()

    private fun org.w3c.dom.NodeList.elements() = (0 until length).map { item(it) as Element }
    private fun Element.all(tag: String) = getElementsByTagName(tag).elements()
    private fun Element.android(name: String) = getAttributeNS("http://schemas.android.com/apk/res/android", name)

    @Test
    fun `one screen takes one or several shared pictures and nothing else`() {
        val takers = activities.filter { activity ->
            activity.all("action").any { it.android("name").startsWith("android.intent.action.SEND") }
        }

        assertEquals(listOf(".presentation.share.ShareActivity"), takers.map { it.android("name") })
        val taker = takers.single()
        assertEquals("true", taker.android("exported"))
        assertEquals(listOf("android.intent.action.SEND", "android.intent.action.SEND_MULTIPLE"), taker.all("action").map { it.android("name") })
        assertEquals(listOf("image/*"), taker.all("data").map { it.android("mimeType") })
        assertEquals("", taker.android("taskAffinity"))
        assertEquals(true, taker.hasAttributeNS("http://schemas.android.com/apk/res/android", "taskAffinity"))
        assertEquals("true", taker.android("excludeFromRecents"))
    }

    @Test
    fun `the main screen's launch mode stays as sign-in needs it`() {
        val main = activities.single { it.android("name") == ".presentation.MainActivity" }

        assertEquals("", main.android("launchMode"))
        assertEquals(listOf("android.intent.action.MAIN"), main.all("action").map { it.android("name") })
    }
}
