package com.yh.fridgesoksok.presentation.share

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yh.fridgesoksok.presentation.common.util.sampledBitmap
import com.yh.fridgesoksok.presentation.common.util.openPictures
import com.yh.fridgesoksok.presentation.common.util.uriToBitmap
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

/** Opening what other apps hand over: a picture of any size, or something that is no picture. */
@RunWith(AndroidJUnit4::class)
class OpenPictureTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun file(bytes: ByteArray) = File(context.cacheDir, "open-picture-test").apply { writeBytes(bytes) }

    // First column and row of each part of an interlaced PNG, and the steps to the next ones
    private val interlacedParts = listOf(
        listOf(0, 0, 8, 8), listOf(4, 0, 8, 8), listOf(0, 4, 4, 8), listOf(2, 0, 4, 4),
        listOf(0, 2, 2, 4), listOf(1, 0, 2, 2), listOf(0, 1, 1, 2)
    )

    // An empty black and white PNG, written row by row: the picture itself never has to fit in the memory
    private fun png(width: Int, height: Int, interlaced: Boolean = false): ByteArray {
        val parts = if (interlaced) interlacedParts else listOf(listOf(0, 0, 1, 1))
        val rows = ByteArrayOutputStream()
        DeflaterOutputStream(rows, Deflater(Deflater.BEST_SPEED)).use { out ->
            for ((column, line, columns, lines) in parts) {
                val partWidth = (width - column + columns - 1) / columns
                val row = ByteArray(1 + (partWidth + 7) / 8)
                repeat((height - line + lines - 1) / lines) { out.write(row) }
            }
        }
        val header = ByteArrayOutputStream().also {
            DataOutputStream(it).apply { writeInt(width); writeInt(height); write(byteArrayOf(1, 0, 0, 0, if (interlaced) 1 else 0)) }
        }
        return ByteArrayOutputStream().also { png ->
            DataOutputStream(png).apply {
                write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
                listOf("IHDR" to header.toByteArray(), "IDAT" to rows.toByteArray(), "IEND" to ByteArray(0)).forEach { (name, data) ->
                    val chunk = name.toByteArray() + data
                    writeInt(data.size)
                    write(chunk)
                    writeInt(CRC32().apply { update(chunk) }.value.toInt())
                }
            }
        }.toByteArray()
    }

    @Test
    fun a_huge_picture_is_read_small() {
        // 8000 x 6000: 192 MB as a full picture
        val picture = file(png(8_000, 6_000))

        val opened = uriToBitmap(context, Uri.fromFile(picture))
        assertEquals(2560 to 1920, opened?.let { it.width to it.height })

        val openedBeforeAndroid9 = sampledBitmap { picture.inputStream() }
        assertEquals(2560 to 1920, openedBeforeAndroid9?.let { it.width to it.height })
    }

    @Test
    fun a_picture_with_too_many_pixels_is_null() {
        for (interlaced in listOf(true, false)) {
            val picture = file(png(8_000, 7_000, interlaced))

            assertNull(uriToBitmap(context, Uri.fromFile(picture)))
            assertNull(sampledBitmap { picture.inputStream() })
        }
    }

    @Test
    fun an_interlaced_picture_of_a_usual_size_is_opened() {
        val picture = file(png(3_000, 1_500, interlaced = true))

        assertEquals(2560 to 1280, uriToBitmap(context, Uri.fromFile(picture))?.let { it.width to it.height })
        assertEquals(2560 to 1280, sampledBitmap { picture.inputStream() }?.let { it.width to it.height })
    }

    @Test
    fun something_that_is_no_picture_is_null() {
        val text = file("not a picture".toByteArray())

        assertNull(uriToBitmap(context, Uri.fromFile(text)))
        assertNull(sampledBitmap { text.inputStream() })
        assertNull(uriToBitmap(context, Uri.parse("content://no.such.provider/1")))
        // A picture that ends half way
        val whole = png(3000, 3000)
        assertNull(uriToBitmap(context, Uri.fromFile(file(whole.copyOf(whole.size / 2)))))
    }

    @Test
    fun before_android_9_the_picture_whose_size_was_read_is_the_one_that_is_opened() {
        // Another app may give a small picture first and a huge one the second time it is asked
        val answers = listOf(png(400, 300), png(8_000, 7_000))
        var asked = 0

        val opened = sampledBitmap { answers[asked++].inputStream() }

        assertEquals(1, asked)
        assertEquals(400 to 300, opened?.let { it.width to it.height })
    }

    @Test
    fun three_large_pictures_are_each_opened_as_small_as_they_are_sent() {
        // 8000 x 6000 each: 192 MB as a full picture
        val addresses = List(3) { index ->
            Uri.fromFile(File(context.cacheDir, "large-$index.png").apply { writeBytes(png(8_000, 6_000)) })
        }

        val pictures = openPictures(context, addresses, ReceiptSource.GALLERY)

        assertEquals(List(3) { 2000 to 1500 }, pictures.bitmaps.map { it.width to it.height })
        assertEquals(0, pictures.notOpened)
        // Alone a picture is opened as before
        assertEquals(2560, openPictures(context, addresses.take(1), ReceiptSource.GALLERY).bitmaps.single().width)
    }

    @Test
    fun every_provider_of_this_app_is_refused() {
        val own = context.packageManager
            .getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PROVIDERS)
            .providers.orEmpty().flatMap { it.authority.split(";") }
        assertTrue(own.isNotEmpty())

        for (authority in own) {
            assertTrue(authority, context.isOwnProvider(authority))
            val share = Intent(Intent.ACTION_SEND).setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, Uri.parse("content://0@$authority/a.png"))
            assertNull(authority, share.sharedPictureAddresses(context::isOwnProvider).single())
        }
        assertFalse(context.isOwnProvider("media"))
        val gallery = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, Uri.parse("content://media/external/images/media/1"))
        assertNotNull(gallery.sharedPictureAddresses(context::isOwnProvider).single())
    }
}
