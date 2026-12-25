package com.yh.fridgesoksok.presentation.common.util

import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class PictureOrNullTest {

    @Test
    fun `whatever goes wrong while a picture is opened, there is just no picture`() {
        assertNull(pictureOrNull { throw IOException("gone") })
        assertNull(pictureOrNull { throw SecurityException("no longer allowed") })
        assertNull(pictureOrNull { throw OutOfMemoryError("too large") })
    }
}
