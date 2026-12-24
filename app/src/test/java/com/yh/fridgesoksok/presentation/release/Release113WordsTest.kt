package com.yh.fridgesoksok.presentation.release

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The lines 1.13 changed, as legal, marketing and the product lead read them (23 Dec 2026), and the lines on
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
