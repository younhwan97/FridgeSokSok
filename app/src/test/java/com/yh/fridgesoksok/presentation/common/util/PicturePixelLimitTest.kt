package com.yh.fridgesoksok.presentation.common.util

import org.junit.Assert.assertEquals
import org.junit.Test

/** Which pictures are opened at all, by their size in pixels and their type. */
class PicturePixelLimitTest {

    private fun assertRefused(refused: Boolean, width: Int, height: Int, mimeType: String?) =
        assertEquals("$width x $height $mimeType", refused, hasTooManyPixels(width, height, mimeType))

    @Test
    fun `the largest photos of phones are opened`() {
        for (type in listOf("image/jpeg", "image/heif")) {
            assertRefused(false, 16_320, 12_240, type)
            assertRefused(false, 21_000, 10_000, type)
            assertRefused(true, 21_001, 10_000, type)
        }
    }

    @Test
    fun `other pictures have a lower limit`() {
        for (type in listOf("image/png", "image/webp", "image/gif", null)) {
            assertRefused(false, 1440, 30_000, type)
            assertRefused(false, 10_000, 5_000, type)
            assertRefused(true, 10_001, 5_000, type)
        }
    }

    @Test
    fun `a size beyond the range of Int is refused`() {
        assertRefused(true, 65_536, 65_536, "image/jpeg")
        assertRefused(true, Int.MAX_VALUE, Int.MAX_VALUE, "image/png")
    }
}
