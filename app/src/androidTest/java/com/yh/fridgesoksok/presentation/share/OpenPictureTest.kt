package com.yh.fridgesoksok.presentation.share

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yh.fridgesoksok.presentation.common.util.sampledBitmap
import com.yh.fridgesoksok.presentation.common.util.uriToBitmap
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

    // An empty black and white PNG, written row by row: the picture itself never has to fit in the memory
    private fun png(width: Int, height: Int): ByteArray {
        val rows = ByteArrayOutputStream()
        DeflaterOutputStream(rows, Deflater(Deflater.BEST_SPEED)).use { out ->
            val row = ByteArray(1 + (width + 7) / 8)
            repeat(height) { out.write(row) }
        }
        val header = ByteArrayOutputStream().also {
            DataOutputStream(it).apply { writeInt(width); writeInt(height); write(byteArrayOf(1, 0, 0, 0, 0)) }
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
        // 16000 x 12000: 768 MB as a full picture
        val picture = file(png(16_000, 12_000))

        val opened = uriToBitmap(context, Uri.fromFile(picture))
        assertEquals(2560 to 1920, opened?.let { it.width to it.height })

        val openedBeforeAndroid9 = sampledBitmap { picture.inputStream() }
        assertEquals(2560 to 1920, openedBeforeAndroid9?.let { it.width to it.height })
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
    fun every_provider_of_this_app_is_refused() {
        val own = context.packageManager
            .getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PROVIDERS)
            .providers.orEmpty().flatMap { it.authority.split(";") }
        assertTrue(own.isNotEmpty())

        for (authority in own) {
            assertTrue(authority, context.isOwnProvider(authority))
            val share = Intent(Intent.ACTION_SEND).setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, Uri.parse("content://0@$authority/a.png"))
            assertNull(authority, share.sharedPictureAddress(context::isOwnProvider))
        }
        assertFalse(context.isOwnProvider("media"))
        val gallery = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, Uri.parse("content://media/external/images/media/1"))
        assertNotNull(gallery.sharedPictureAddress(context::isOwnProvider))
    }
}
