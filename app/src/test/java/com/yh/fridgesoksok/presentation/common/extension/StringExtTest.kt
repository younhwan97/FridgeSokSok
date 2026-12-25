package com.yh.fridgesoksok.presentation.common.extension

import org.junit.Assert.assertEquals
import org.junit.Test

class StringExtTest {

    @Test
    fun `only the last space becomes one that cannot break`() {
        assertEquals("소비기한 2026.12.21 · 날짜\u00A0확인", "소비기한 2026.12.21 · 날짜 확인".keepLastWordsTogether())
        assertEquals("소비기한", "소비기한".keepLastWordsTogether())
    }
}
