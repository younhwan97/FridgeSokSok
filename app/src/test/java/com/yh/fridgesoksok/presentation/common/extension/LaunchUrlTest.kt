package com.yh.fridgesoksok.presentation.common.extension

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchUrlTest {

    // Records startActivity calls; throws like a phone with no browser when asked to
    private class RecordingContext(private val hasBrowser: Boolean) : ContextWrapper(null) {
        var started = 0

        override fun startActivity(intent: Intent?) {
            if (!hasBrowser) throw ActivityNotFoundException()
            started++
        }
    }

    @Test
    fun `opens the browser once and reports success`() {
        val context = RecordingContext(hasBrowser = true)

        assertTrue(launchUrl(context, "https://soksok.io/privacy"))
        assertEquals(1, context.started)
    }

    @Test
    fun `reports failure instead of crashing when no app can open the link`() {
        val context = RecordingContext(hasBrowser = false)

        assertFalse(launchUrl(context, "https://soksok.io/privacy"))
    }
}
