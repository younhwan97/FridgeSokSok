package com.yh.fridgesoksok.presentation.share

import android.app.ActivityManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.yh.fridgesoksok.di.sharedPictureInbox
import com.yh.fridgesoksok.presentation.MainActivity
import com.yh.fridgesoksok.presentation.common.util.openPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import kotlinx.coroutines.launch

/**
 * The door for pictures shared from another app: puts them in [SharedPictureInbox] and brings the app to the front.
 *
 * It is a screen of its own (nothing to see, gone in a moment) so that [MainActivity] never holds the share:
 * a rotation, a restore or the recent apps list cannot send them again, there is no second copy of the app
 * inside the sender's task, and MainActivity's launch mode, which the Kakao and Naver sign-in come back to, stays.
 * The right to read the addresses lasts as long as this activity, so it stays behind the app until all are open.
 */
class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isReopened = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (isReopened || !intent.isPictureShare()) {
            finish()
            return
        }
        val addresses = intent.sharedPictureAddresses(::isOwnProvider)
        val opening = sharedPictureInbox().receive { isWanted ->
            openPictures(applicationContext, addresses, ReceiptSource.SHARE, isWanted)
        }
        lifecycleScope.launch {
            opening.join()
            finish()
        }
        showApp()
    }

    // Back in the sender's app before the pictures were open: do not lie over it
    override fun onRestart() {
        super.onRestart()
        finish()
    }

    /** Brings the open app to the front as it is, whatever screen is on top of it, or starts it as its icon does. */
    private fun showApp() {
        val openApp = getSystemService(ActivityManager::class.java).appTasks.firstOrNull { task ->
            // The task can be gone by the time it is asked
            runCatching { task.taskInfo.baseActivity?.className }.getOrNull() == MainActivity::class.java.name
        }
        if (openApp != null && runCatching { openApp.moveToFront() }.isSuccess) return
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
