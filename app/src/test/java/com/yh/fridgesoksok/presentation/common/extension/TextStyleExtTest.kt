package com.yh.fridgesoksok.presentation.common.extension

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

class TextStyleExtTest {

    // Android applies phrase (word) wrapping to Korean only when the text locale is Korean,
    // so the style must carry it instead of relying on the phone's language.
    @Test
    fun `한국어 글은 기기 언어와 상관없이 단어 단위로 줄바꿈해야 한다`() {
        val style = TextStyle().koreanWordWrap()

        assertEquals(LineBreak.WordBreak.Phrase, style.lineBreak.wordBreak)
        assertEquals(LineBreak.Paragraph.strategy, style.lineBreak.strategy)
        assertEquals("ko", style.localeList?.first()?.language)
    }

    // The scan-failure message: even lines, so "보세요." is not left alone on a third line at 360dp
    @Test
    fun `짧은 안내 문구는 단어 단위로 줄 길이를 고르게 나눠야 한다`() {
        val style = TextStyle(fontSize = 14.sp).koreanBalancedWrap()

        assertEquals(LineBreak.WordBreak.Phrase, style.lineBreak.wordBreak)
        assertEquals(LineBreak.Strategy.Balanced, style.lineBreak.strategy)
        assertEquals(LineBreak.Paragraph.strictness, style.lineBreak.strictness)
        assertEquals("ko", style.localeList?.first()?.language)
        assertEquals(14.sp, style.fontSize)
    }

    @Test
    fun `줄바꿈 설정 외의 글자 모양은 그대로 둬야 한다`() {
        val style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp).koreanWordWrap()

        assertEquals(14.sp, style.fontSize)
        assertEquals(20.sp, style.lineHeight)
    }
}
