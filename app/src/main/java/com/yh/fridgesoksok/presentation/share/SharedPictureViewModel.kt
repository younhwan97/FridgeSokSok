package com.yh.fridgesoksok.presentation.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yh.fridgesoksok.common.ApiUsage
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.model.remainingOrNull
import com.yh.fridgesoksok.domain.usecase.GetApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetLocalApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.MarkReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateApiUsageUseCase
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.ref.WeakReference
import javax.inject.Inject

/** What a screen that can take shared pictures has to do next. */
enum class SharedPictureStep {
    // Show the scan notice first
    NOTICE,

    // No scans left today: say so (the pictures are already gone)
    USED_UP,

    // Take the pictures and scan them
    READY
}

/**
 * What stands between shared pictures and their scan, in the order of the add menu: the scans left today, then the
 * scan notice when it has not been seen. Activity-scoped, because they may be taken on the home screen or on
 * the upload screen (see [SharedPictureEffect]).
 */
@HiltViewModel
class SharedPictureViewModel @Inject constructor(
    private val inbox: SharedPictureInbox,
    private val getReceiptNoticeSeenUseCase: GetReceiptNoticeSeenUseCase,
    private val markReceiptNoticeSeenUseCase: MarkReceiptNoticeSeenUseCase,
    private val getApiUsageUseCase: GetApiUsageUseCase,
    private val updateApiUsageUseCase: UpdateApiUsageUseCase,
    private val getLocalApiUsageUseCase: GetLocalApiUsageUseCase
) : ViewModel() {

    val pictures = inbox.pictures

    private val _step = MutableStateFlow<SharedPictureStep?>(null)
    val step = _step.asStateFlow()

    // The share the current step is about, so that asking again (rotation, another screen) starts nothing new.
    // Held weakly: only the inbox keeps the pictures, and lets them go
    private var checked = WeakReference<ReceiptPictures>(null)
    private var checking: Job? = null

    /** Called by a screen that can take the waiting pictures now. */
    fun check() {
        val waiting = pictures.value ?: return
        if (waiting === checked.get()) return
        checked = WeakReference(waiting)
        _step.value = null
        checking?.cancel()
        checking = viewModelScope.launch {
            val remaining = remainingScans()
            if (pictures.value !== waiting) return@launch
            _step.value = when {
                remaining == 0 -> {
                    inbox.letGo()
                    SharedPictureStep.USED_UP
                }
                !getReceiptNoticeSeenUseCase() -> SharedPictureStep.NOTICE
                else -> SharedPictureStep.READY
            }
        }
    }

    /** Notice confirmed: store it as seen and go on. */
    fun confirmNotice() {
        if (_step.value != SharedPictureStep.NOTICE) return
        markReceiptNoticeSeenUseCase().launchIn(viewModelScope)
        _step.value = SharedPictureStep.READY
    }

    /** Notice cancelled, or the user left: nothing is sent and the pictures are dropped. */
    fun letGo() {
        checking?.cancel()
        _step.value = null
        inbox.letGo()
    }

    fun usedUpShown() {
        if (_step.value == SharedPictureStep.USED_UP) _step.value = null
    }

    /** Hands the pictures over, once. */
    fun take(): ReceiptPictures? {
        if (_step.value != SharedPictureStep.READY) return null
        val taken = pictures.value
        letGo()
        return taken
    }

    /**
     * Scans left today, null while unknown. The app may have been open since yesterday, so the server is asked;
     * without an answer in time the stored count is used, as the add menu does.
     */
    private suspend fun remainingScans(): Int? {
        val answer = withTimeoutOrNull(COUNT_TIMEOUT_MS) { getApiUsageUseCase().first { it !is Resource.Loading } }
        val usages = (answer as? Resource.Success)?.data
            ?: return getLocalApiUsageUseCase(ApiUsage.RECEIPT_OCR.key).remainingOrNull()
        updateApiUsageUseCase(usages).launchIn(viewModelScope)
        return usages.find { it.feature == ApiUsage.RECEIPT_OCR.key }?.remainingOrNull()
    }

    private companion object {
        const val COUNT_TIMEOUT_MS = 3_000L
    }
}
