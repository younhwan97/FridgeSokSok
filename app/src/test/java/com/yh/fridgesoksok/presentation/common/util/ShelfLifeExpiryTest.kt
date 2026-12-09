package com.yh.fridgesoksok.presentation.common.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ShelfLifeExpiryTest {

    private val today = LocalDate.of(2026, 11, 8)

    @Test
    fun `shelf life is counted from the start of today`() {
        assertEquals(LocalDate.of(2026, 11, 11), shelfLifeExpiryDate(72, today))
        // A part day is dropped, so the date does not depend on the time of day
        assertEquals(LocalDate.of(2026, 11, 9), shelfLifeExpiryDate(36, today))
        assertEquals(today, shelfLifeExpiryDate(0, today))
    }
}
