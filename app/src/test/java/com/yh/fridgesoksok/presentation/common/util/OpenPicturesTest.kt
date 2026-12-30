package com.yh.fridgesoksok.presentation.common.util

import android.app.Application
import android.graphics.Bitmap
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

/** Opening the pictures of one scan: up to three, one after another, and none lost without a word. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, manifest = Config.NONE)
class OpenPicturesTest {

    private val bitmaps = List(4) { Bitmap.createBitmap(it + 1, 1, Bitmap.Config.ARGB_8888) }

    private fun open(count: Int, unreadable: Set<Int> = emptySet(), opened: MutableList<Int> = mutableListOf()) =
        openPictures((0 until count).toList(), ReceiptSource.GALLERY) { index ->
            opened += index
            bitmaps[index].takeUnless { index in unreadable }
        }

    @Test
    fun `one, two and three pictures are opened in their order`() {
        for (count in 1..3) {
            val pictures = open(count)

            assertEquals(bitmaps.take(count), pictures.bitmaps)
            assertEquals(ReceiptSource.GALLERY, pictures.source)
            assertEquals(0, pictures.notOpened)
            assertFalse(pictures.isCut)
        }
    }

    @Test
    fun `of four pictures the first three are opened, and it is known that one was left out`() {
        val opened = mutableListOf<Int>()

        val pictures = open(4, opened = opened)

        assertEquals(bitmaps.take(3), pictures.bitmaps)
        assertEquals(listOf(0, 1, 2), opened)
        assertTrue(pictures.isCut)
    }

    @Test
    fun `a picture that cannot be opened is counted and the others stay`() {
        for (bad in 0..2) {
            val pictures = open(3, unreadable = setOf(bad))

            assertEquals(bitmaps.take(3) - bitmaps[bad], pictures.bitmaps)
            assertEquals(1, pictures.notOpened)
        }
        assertEquals(3, open(3, unreadable = setOf(0, 1, 2)).notOpened)
    }

    @Test
    fun `nothing further is opened once the pictures are no longer wanted`() {
        val opened = mutableListOf<Int>()

        openPictures(listOf(0, 1, 2), ReceiptSource.SHARE, isWanted = { opened.size < 1 }) { index ->
            opened += index
            bitmaps[index]
        }

        assertEquals(listOf(0), opened)
    }

    @Test
    fun `a picture is read from its address once`() {
        var opened = 0
        val answers = listOf("a small picture", "another, much larger one")

        val bytes = readOnce(limit = 100) { answers[opened++].byteInputStream() }

        assertEquals(1, opened)
        // Read twice from what was kept, the same both times
        repeat(2) { assertEquals(answers[0], bytes?.invoke()?.reader()?.readText()) }
    }

    @Test
    fun `reading stops at the limit`() {
        assertEquals(100, readOnce(100) { ByteArrayInputStream(ByteArray(100)) }?.invoke()?.readBytes()?.size)
        assertSame(null, readOnce(100) { ByteArrayInputStream(ByteArray(101)) })

        var given = 0L
        val endless = object : InputStream() {
            override fun read() = 0.also { given++ }
            override fun read(b: ByteArray, off: Int, len: Int) = len.also { given += len }
        }
        assertSame(null, readOnce(3_000_000) { endless })
        assertTrue("read $given bytes", given <= 3_000_000 + 1)
    }

    @Test
    fun `a picture is closed after reading, also when that fails`() {
        var closed = 0
        class Source(val broken: Boolean) : ByteArrayInputStream(ByteArray(10)) {
            override fun read(b: ByteArray, off: Int, len: Int) = if (broken) throw IOException() else super.read(b, off, len)
            override fun close() { closed++ }
        }

        readOnce(100) { Source(broken = false) }
        runCatching { readOnce(100) { Source(broken = true) } }

        assertEquals(2, closed)
    }
}
