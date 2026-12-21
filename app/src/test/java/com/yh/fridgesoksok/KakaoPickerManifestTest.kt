package com.yh.fridgesoksok

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The Kakao SDK bundle (`v2-all`) brings the friend picker's two screens into the app's manifest, although
 * the app never opens the picker (it uses Kakao for sign-in only). Started without the picker's settings,
 * which only `PickerClient` adds, they crash with IllegalStateException "Picker is not set"
 * (Crashlytics, 1.8 (20), 15 Nov 2026). The app's manifest removes them, so nothing can start them.
 * `KakaoPickerActivitiesTest` (androidTest) checks the installed app.
 */
class KakaoPickerManifestTest {

    @Test
    fun `the manifest removes both Kakao friend picker screens`() {
        // Gradle runs unit tests from the app module directory
        val manifest = DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(File("src/main/AndroidManifest.xml"))
        val activities = manifest.getElementsByTagName("activity")
        val removed = (0 until activities.length)
            .map { activities.item(it) as Element }
            .filter { it.getAttributeNS(TOOLS, "node") == "remove" }
            .map { it.getAttributeNS(ANDROID, "name") }
            .toSet()

        assertEquals(PICKER_ACTIVITIES, removed.filter { it.startsWith("com.kakao.sdk.friend.") }.toSet())
    }

    companion object {
        private const val ANDROID = "http://schemas.android.com/apk/res/android"
        private const val TOOLS = "http://schemas.android.com/tools"

        val PICKER_ACTIVITIES = setOf(
            "com.kakao.sdk.friend.core.view.FullPickerActivity",
            "com.kakao.sdk.friend.core.view.PopupPickerActivity",
        )
    }
}
