package com.yh.fridgesoksok.presentation.share

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.yh.fridgesoksok.di.SharedPictureEntryPoint
import dagger.hilt.internal.GeneratedComponent
import dagger.hilt.internal.GeneratedComponentManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The app as [ShareActivity] sees it: only the inbox. */
class InboxOnlyApplication : Application(), GeneratedComponentManager<Any> {
    // Opens a picture at once, on the calling thread
    val inbox = SharedPictureInbox(CoroutineScope(Dispatchers.Unconfined))

    override fun generatedComponent(): Any = object : GeneratedComponent, SharedPictureEntryPoint {
        override fun sharedPictureInbox() = inbox
    }
}

/** A share is taken once: not again when the system re-creates its screen or reopens it from the recent apps list. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = InboxOnlyApplication::class, manifest = Config.NONE)
class ShareActivityTest {

    private val app get() = RuntimeEnvironment.getApplication() as InboxOnlyApplication

    private fun share(flags: Int = 0) = Intent(Intent.ACTION_SEND).setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, Uri.parse("content://sender/picture.png"))
        .addFlags(flags)

    private fun open(intent: Intent, saved: Bundle? = null): ShareActivity =
        Robolectric.buildActivity(ShareActivity::class.java, intent).create(saved).get()

    @Test
    fun `a new share puts one picture in the inbox and opens the app`() {
        open(share())

        // The made-up address leads to no picture, which waits as unreadable
        assertNotNull(app.inbox.pictures.value)
        assertEquals("com.yh.fridgesoksok.presentation.MainActivity", shadowOf(app).nextStartedActivity?.component?.className)
    }

    @Test
    fun `a share of several pictures puts all of them in the inbox at once`() {
        val addresses = arrayListOf(Uri.parse("content://sender/1.png"), Uri.parse("content://sender/2.png"))

        open(Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM, addresses))

        assertEquals(2, app.inbox.pictures.value?.notOpened)
    }

    @Test
    fun `re-created by the system it takes nothing and closes`() {
        assertTakesNothing(open(share(), saved = Bundle()))
    }

    @Test
    fun `reopened from the recent apps list it takes nothing and closes`() {
        assertTakesNothing(open(share(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)))
    }

    private fun assertTakesNothing(activity: ShareActivity) {
        assertNull(app.inbox.pictures.value)
        assertNull(shadowOf(app).nextStartedActivity)
        assertTrue(activity.isFinishing)
    }
}
