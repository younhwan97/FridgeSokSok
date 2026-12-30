package com.yh.fridgesoksok.presentation.share

import android.app.Application
import android.graphics.Bitmap
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The one place a shared picture waits, in memory only. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, manifest = Config.NONE)
class SharedPictureInboxTest {

    private fun bitmap() = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private fun shared(vararg bitmaps: Bitmap = arrayOf(bitmap())) = ReceiptPictures(bitmaps.toList(), ReceiptSource.SHARE)

    @Test
    fun `a shared picture is opened at once and waits`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)
        val bitmap = bitmap()

        val opening = inbox.receive { shared(bitmap) }
        runCurrent()

        assertTrue("the sender's address is no longer needed", opening.isCompleted)
        assertSame(bitmap, inbox.pictures.value?.bitmaps?.singleOrNull())
        assertEquals(ReceiptSource.SHARE, inbox.pictures.value?.source)
    }

    @Test
    fun `a picture that cannot be opened waits as unreadable`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)

        inbox.receive { ReceiptPictures(emptyList(), ReceiptSource.SHARE, notOpened = 1) }
        runCurrent()

        assertNotNull(inbox.pictures.value)
        assertNull(inbox.pictures.value?.bitmaps?.singleOrNull())
    }

    @Test
    fun `letting go drops a waiting picture and one still being opened`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)
        inbox.receive { shared() }
        runCurrent()
        assertNotNull(inbox.pictures.value)
        inbox.letGo()
        assertNull(inbox.pictures.value)

        inbox.receive { shared().also { inbox.letGo() } }
        runCurrent()

        assertNull(inbox.pictures.value)
    }

    @Test
    fun `a later share takes the place of one still being opened`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)
        val second = bitmap()

        inbox.receive { shared().also { inbox.receive { shared(second) } } }
        runCurrent()

        assertSame(second, inbox.pictures.value?.bitmaps?.singleOrNull())
    }

    @Test
    fun `a share that is no longer wanted is told so between two pictures`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)
        val wanted = mutableListOf<Boolean>()

        inbox.receive { isWanted ->
            wanted += isWanted()
            inbox.receive { shared() }
            wanted += isWanted()
            shared()
        }
        runCurrent()

        assertEquals(listOf(true, false), wanted)
    }

    @Test
    fun `a picture nobody comes back for is let go`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)
        inbox.receive { shared() }
        advanceTimeBy(SharedPictureInbox.WAIT_LIMIT_MS - 1)
        assertNotNull(inbox.pictures.value)

        // A new share starts its own wait
        inbox.receive { shared() }
        advanceTimeBy(SharedPictureInbox.WAIT_LIMIT_MS - 1)
        assertNotNull(inbox.pictures.value)
        advanceTimeBy(2)

        assertNull(inbox.pictures.value)
    }
}
