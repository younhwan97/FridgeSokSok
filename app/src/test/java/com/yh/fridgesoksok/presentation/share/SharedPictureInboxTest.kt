package com.yh.fridgesoksok.presentation.share

import android.app.Application
import android.graphics.Bitmap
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

    @Test
    fun `a shared picture is opened at once and waits`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)
        val bitmap = bitmap()

        val opening = inbox.receive { bitmap }
        runCurrent()

        assertTrue("the sender's address is no longer needed", opening.isCompleted)
        assertSame(bitmap, inbox.picture.value?.bitmap)
        assertEquals(ReceiptSource.SHARE, inbox.picture.value?.source)
    }

    @Test
    fun `a picture that cannot be opened waits as unreadable`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)

        inbox.receive { null }
        runCurrent()

        assertNotNull(inbox.picture.value)
        assertNull(inbox.picture.value?.bitmap)
    }

    @Test
    fun `letting go drops a waiting picture and one still being opened`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)
        inbox.receive { bitmap() }
        runCurrent()
        assertNotNull(inbox.picture.value)
        inbox.letGo()
        assertNull(inbox.picture.value)

        inbox.receive { bitmap().also { inbox.letGo() } }
        runCurrent()

        assertNull(inbox.picture.value)
    }

    @Test
    fun `a later share takes the place of one still being opened`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)
        val second = bitmap()

        inbox.receive { bitmap().also { inbox.receive { second } } }
        runCurrent()

        assertSame(second, inbox.picture.value?.bitmap)
    }

    @Test
    fun `a picture nobody comes back for is let go`() = runTest {
        val inbox = SharedPictureInbox(backgroundScope)
        inbox.receive { bitmap() }
        advanceTimeBy(SharedPictureInbox.WAIT_LIMIT_MS - 1)
        assertNotNull(inbox.picture.value)

        // A new share starts its own wait
        inbox.receive { bitmap() }
        advanceTimeBy(SharedPictureInbox.WAIT_LIMIT_MS - 1)
        assertNotNull(inbox.picture.value)
        advanceTimeBy(2)

        assertNull(inbox.picture.value)
    }
}
