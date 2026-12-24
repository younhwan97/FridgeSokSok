package com.yh.fridgesoksok.presentation.release

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The lines 1.13 changed, as the product lead set them (23 Dec 2026) and legal and marketing passed or corrected them (24 Dec), and the lines on
 * the login screen that must stay: /privacy names the guest button by its label.
 */
class Release113WordsTest {

    private val strings = Regex("""<string name="([^"]+)">(.*?)</string>""")
        .findAll(File("src/main/res/values/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun `the empty fridge says to photograph a receipt`() {
        assertEquals("""오른쪽 아래 + 버튼으로 영수증을 찍어\n장 본 식품을 추가해 보세요""", strings["fridge_empty_message"])
    }

    @Test
    fun `the login screen says what the app does, in two lines`() {
        assertEquals("""영수증을 찍으면 장 본 식품에\n예상 소비기한 날짜가 채워져요.""", strings["login_welcome_message"])
    }

    @Test
    fun `a scan that read nothing does not ask for the whole receipt`() {
        // Legal, 24 Dec 2026: the notice before a scan asks people to cover card and membership numbers,
        // so the line must not ask for the whole receipt. Marketing added where the + button is on this screen.
        assertEquals(
            "영수증을 읽지 못했어요. 밝은 곳에서 식품 이름이 잘 보이게 다시 찍거나, 오른쪽 위 + 버튼으로 직접 추가해 보세요.",
            strings["error_receipt_recognition_failed"]
        )
    }

    @Test
    fun `the guest button keeps its label`() {
        assertTrue(strings.values.contains("임시로 로그인하기"))
        assertTrue(strings.values.contains("3초만에 로그인하기"))
    }

    @Test
    fun `the update pill is solid`() {
        val pill = File("src/main/java/com/yh/fridgesoksok/presentation/common/comp/SnackBar.kt").readText()
        assertTrue(pill.contains("Color(0xFF333333)"))
        assertTrue("no see-through pill", !pill.contains("0xCC333333"))
    }
}
