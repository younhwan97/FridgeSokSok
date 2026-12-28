package com.yh.fridgesoksok

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The app loads https addresses only and uses Kakao for sign-in only, so its manifest keeps plain http off and
 * leaves out the certificate screen of the Kakao SDK bundle (`v2-all`), whatever the bundle's manifests say.
 * `KakaoBundleInstalledTest` (androidTest) checks the installed app, i.e. the merged manifest.
 */
class KakaoBundleManifestTest {

    // Gradle runs unit tests from the app module directory
    private val manifest = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(File("src/main/AndroidManifest.xml"))

    @Test
    fun `plain http is off whatever a library says`() {
        val application = manifest.getElementsByTagName("application").item(0) as Element

        assertEquals("false", application.getAttributeNS(ANDROID, "usesCleartextTraffic"))
        assertEquals(
            true,
            "android:usesCleartextTraffic" in application.getAttributeNS(TOOLS, "replace").split(",").map { it.trim() }
        )
        // A network security config would take the place of usesCleartextTraffic
        assertEquals("", application.getAttributeNS(ANDROID, "networkSecurityConfig"))
    }

    @Test
    fun `the Kakao certificate screen is removed`() {
        val activities = manifest.getElementsByTagName("activity")
        val certScreens = (0 until activities.length)
            .map { activities.item(it) as Element }
            .filter { it.getAttributeNS(ANDROID, "name").startsWith("com.kakao.sdk.cert.") }

        assertEquals(
            listOf("com.kakao.sdk.cert.CertServiceHandlerActivity" to "remove"),
            certScreens.map { it.getAttributeNS(ANDROID, "name") to it.getAttributeNS(TOOLS, "node") }
        )
    }

    companion object {
        private const val ANDROID = "http://schemas.android.com/apk/res/android"
        private const val TOOLS = "http://schemas.android.com/tools"
    }
}
