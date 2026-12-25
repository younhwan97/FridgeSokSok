package com.yh.fridgesoksok.presentation.share

import android.app.Application
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Which address of a share is read: only content:// of another app, and nothing else from the intent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, manifest = Config.NONE)
class SharedPictureAddressTest {

    private fun share(stream: Uri?, type: String? = "image/png", action: String = Intent.ACTION_SEND) =
        Intent(action).setType(type).apply { stream?.let { putExtra(Intent.EXTRA_STREAM, it) } }

    private fun Intent.address() = sharedPictureAddress { it == OWN }

    @Test
    fun `a picture of another app is read`() {
        val uri = Uri.parse("content://media/external/images/media/12")

        assertTrue(share(uri).isPictureShare())
        assertEquals(uri, share(uri).address())
    }

    @Test
    fun `every other kind of address is refused`() {
        listOf(
            "file:///data/data/com.yh.fridgesoksok/shared_prefs/user_info.xml", "file:///sdcard/a.png",
            "android.resource://com.yh.fridgesoksok/drawable/logo01", "https://example.com/a.png",
            "data:image/png;base64,AAAA", "content:///a.png", "a.png", ""
        ).forEach { assertNull(it, share(Uri.parse(it)).address()) }
    }

    @Test
    fun `a provider of this app is refused, also with a user number in front`() {
        assertNull(share(Uri.parse("content://$OWN/a.png")).address())
        assertNull(share(Uri.parse("content://0@$OWN/a.png")).address())
        assertNull(share(Uri.parse("content://0%40$OWN/a.png")).address())
    }

    @Test
    fun `a share without a picture has no address`() {
        assertNull(share(null).address())
        assertNull(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, "content://media/1").address())
    }

    @Test
    fun `nothing else in the intent is used`() {
        val other = Uri.parse("content://media/2")
        val intent = share(null).apply {
            setDataAndType(other, "image/png")
            clipData = ClipData.newRawUri("", other)
            putExtra(Intent.EXTRA_TEXT, other.toString())
        }

        assertNull(intent.address())
    }

    @Test
    fun `only one shared picture counts as a share`() {
        val uri = Uri.parse("content://media/1")
        assertFalse(share(uri, type = "text/plain").isPictureShare())
        assertFalse(share(uri, type = null).isPictureShare())
        assertFalse(share(uri, action = Intent.ACTION_SEND_MULTIPLE).isPictureShare())
        assertFalse(share(uri, action = Intent.ACTION_VIEW).isPictureShare())
    }

    private companion object {
        const val OWN = "com.yh.fridgesoksok.androidx-startup"
    }
}
