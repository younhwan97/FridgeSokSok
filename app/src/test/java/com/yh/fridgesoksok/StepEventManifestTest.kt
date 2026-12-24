package com.yh.fridgesoksok

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 단계 이벤트를 우리 서버로 보내게 된 뒤에도 Firebase Analytics 는 꺼져 있고 광고 ID 권한은 없다 (법무 7절 7).
 * 앱의 매니페스트(src/main/AndroidManifest.xml)를 확인한다: 두 meta-data 값과,
 * firebase-analytics 가 병합해 넣는 광고 ID 권한 세 개를 지우는 tools:node="remove".
 */
class StepEventManifestTest {

    // Gradle 은 단위 테스트를 app 모듈 디렉터리에서 실행한다
    private val manifest = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(File("src/main/AndroidManifest.xml"))

    private fun elements(tag: String): List<Element> =
        manifest.getElementsByTagName(tag).let { nodes -> (0 until nodes.length).map { nodes.item(it) as Element } }

    private fun metaData(name: String): List<String> =
        elements("meta-data")
            .filter { it.getAttributeNS(ANDROID, "name") == name }
            .map { it.getAttributeNS(ANDROID, "value") }

    @Test
    fun `Firebase Analytics 수집은 꺼져 있다`() {
        assertEquals(listOf("true"), metaData("firebase_analytics_collection_deactivated"))
    }

    @Test
    fun `광고 ID 수집은 꺼져 있다`() {
        assertEquals(listOf("false"), metaData("google_analytics_adid_collection_enabled"))
    }

    @Test
    fun `광고 ID 권한 세 개는 모두 지운다`() {
        val adPermissions = elements("uses-permission")
            .filter { it.getAttributeNS(ANDROID, "name") in AD_ID_PERMISSIONS }

        // 선언된 것은 전부 remove 이고, 세 개 모두 remove 로 선언되어 있다
        assertEquals(
            AD_ID_PERMISSIONS,
            adPermissions.filter { it.getAttributeNS(TOOLS, "node") == "remove" }
                .map { it.getAttributeNS(ANDROID, "name") }.toSet()
        )
        assertEquals(emptyList<Element>(), adPermissions.filter { it.getAttributeNS(TOOLS, "node") != "remove" })
    }

    companion object {
        private const val ANDROID = "http://schemas.android.com/apk/res/android"
        private const val TOOLS = "http://schemas.android.com/tools"

        val AD_ID_PERMISSIONS = setOf(
            "com.google.android.gms.permission.AD_ID",
            "android.permission.ACCESS_ADSERVICES_AD_ID",
            "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
        )
    }
}
