package com.yh.fridgesoksok.presentation.share

import com.yh.fridgesoksok.di.ApplicationScope
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where the pictures of one share from another app wait until a screen can take them (after the splash, sign-in and
 * the scan notice). They are held in memory only, never in a file, so they are gone with the process.
 * There is one place: a later share takes it over, and pictures nobody came back for are let go after [WAIT_LIMIT_MS].
 */
@Singleton
class SharedPictureInbox @Inject constructor(@ApplicationScope private val scope: CoroutineScope) {

    private val lock = Any()
    private var opening: Job? = null
    private var waiting: Job? = null

    private val _pictures = MutableStateFlow<ReceiptPictures?>(null)
    val pictures = _pictures.asStateFlow()

    /**
     * Opens a share at once, away from the main thread. Pictures that cannot be opened wait as well (as a count), so
     * that the user is told. [open] can ask whether the share is still wanted, to stop between two pictures.
     * The returned job ends when [open] is no longer needed.
     */
    fun receive(open: (isWanted: () -> Boolean) -> ReceiptPictures): Job = synchronized(lock) {
        letGo()
        val job = Job()
        opening = job
        scope.launch {
            try {
                val pictures = open { synchronized(lock) { opening === job } }
                synchronized(lock) { if (opening === job) putDown(pictures) }
            } finally {
                job.complete()
            }
        }
        job
    }

    private fun putDown(pictures: ReceiptPictures) {
        opening = null
        _pictures.value = pictures
        waiting = scope.launch {
            delay(WAIT_LIMIT_MS)
            synchronized(lock) { if (_pictures.value === pictures) _pictures.value = null }
        }
    }

    /** Drops the pictures, also when they are still being opened. */
    fun letGo() = synchronized(lock) {
        opening = null
        waiting?.cancel()
        waiting = null
        _pictures.value = null
    }

    companion object {
        const val WAIT_LIMIT_MS = 10 * 60 * 1000L
    }
}
