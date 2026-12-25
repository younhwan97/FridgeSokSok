package com.yh.fridgesoksok.presentation.share

import android.graphics.Bitmap
import com.yh.fridgesoksok.di.ApplicationScope
import com.yh.fridgesoksok.presentation.model.ReceiptPicture
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where a picture shared from another app waits until a screen can take it (after the splash, sign-in and the
 * scan notice). It is held in memory only, never in a file, so it is gone with the process.
 * There is one place: a later share takes it over, and a picture nobody came back for is let go after [WAIT_LIMIT_MS].
 */
@Singleton
class SharedPictureInbox @Inject constructor(@ApplicationScope private val scope: CoroutineScope) {

    private val lock = Any()
    private var opening: Job? = null
    private var waiting: Job? = null

    private val _picture = MutableStateFlow<ReceiptPicture?>(null)
    val picture = _picture.asStateFlow()

    /**
     * Opens a shared picture at once, away from the main thread. A picture that cannot be opened ([open] gives null)
     * waits as well, so that the user is told. The returned job ends when [open] is no longer needed.
     */
    fun receive(open: () -> Bitmap?): Job = synchronized(lock) {
        letGo()
        val job = Job()
        opening = job
        scope.launch {
            try {
                val picture = ReceiptPicture(open(), ReceiptSource.SHARE)
                synchronized(lock) { if (opening === job) putDown(picture) }
            } finally {
                job.complete()
            }
        }
        job
    }

    private fun putDown(picture: ReceiptPicture) {
        opening = null
        _picture.value = picture
        waiting = scope.launch {
            delay(WAIT_LIMIT_MS)
            synchronized(lock) { if (_picture.value === picture) _picture.value = null }
        }
    }

    /** Drops the picture, also one that is still being opened. */
    fun letGo() = synchronized(lock) {
        opening = null
        waiting?.cancel()
        waiting = null
        _picture.value = null
    }

    companion object {
        const val WAIT_LIMIT_MS = 10 * 60 * 1000L
    }
}
