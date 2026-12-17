package com.yh.fridgesoksok.presentation.update

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.ktx.requestAppUpdateInfo
import com.google.android.play.core.ktx.requestCompleteUpdate
import com.yh.fridgesoksok.common.Logger
import com.yh.fridgesoksok.domain.repository.AppUpdatePromptRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * The in-app update prompt of the home screen (Google Play In-App Updates, flexible flow only: the
 * app stays usable while the update downloads; the immediate, blocking flow is never used).
 *
 * - [onHomeOpened]: asks Play whether a newer version exists. When one does and Play's dialog was not
 *   shown today, [updatePrompt] hands the screen the update to show Play's own dialog with
 *   ([startUpdate]). A download that already finished sets [updateDownloaded] instead.
 * - [updateDownloaded]: the screen shows the "새 버전이 준비됐어요" snackbar, whose 다시 시작 action calls
 *   [completeUpdate].
 * - Silence: when Play is missing, the phone is offline or the app was not installed from Play, the
 *   request fails and nothing is shown. The day is only used up when the dialog really opened, so a
 *   prompt the screen could not show (receipt scan, recipe wait, screen left) comes on the next visit.
 */
@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val appUpdateManager: AppUpdateManager,
    private val promptRepository: AppUpdatePromptRepository
) : ViewModel() {

    // Replaced in tests
    internal var today: () -> LocalDate = { LocalDate.now() }

    // An update is downloaded and waits for a restart
    private val _updateDownloaded = MutableStateFlow(false)
    val updateDownloaded = _updateDownloaded.asStateFlow()

    // An update Play's dialog may be shown for now (the screen answers with startUpdate)
    private val _updatePrompt = MutableSharedFlow<AppUpdateInfo>()
    val updatePrompt = _updatePrompt.asSharedFlow()

    private var isChecking = false

    private val installListener = InstallStateUpdatedListener { state ->
        _updateDownloaded.value = state.installStatus() == InstallStatus.DOWNLOADED
    }

    init {
        quietly("registerListener") { appUpdateManager.registerListener(installListener) }
    }

    /** The fridge home screen came to the front. */
    fun onHomeOpened() {
        if (isChecking) return
        isChecking = true
        viewModelScope.launch {
            try {
                val info = appUpdateManager.requestAppUpdateInfo()
                when {
                    info.installStatus() == InstallStatus.DOWNLOADED -> _updateDownloaded.value = true
                    isPromptDue(info) -> _updatePrompt.emit(info)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // No Play Store, offline, or not installed from Play: stay silent
                Logger.d(TAG, "No update check: ${e.message}")
            } finally {
                isChecking = false
            }
        }
    }

    /**
     * Shows Play's own update dialog (flexible flow) and uses up today's prompt.
     * @return true when the dialog was opened
     */
    fun startUpdate(info: AppUpdateInfo, launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean {
        if (!isPromptDue(info)) return false
        val started = quietly("startUpdateFlowForResult") {
            appUpdateManager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
            )
        } ?: false
        if (started) promptRepository.savePromptDay(today().toString())
        return started
    }

    /** 다시 시작 on the snackbar: installs the downloaded update and restarts the app. */
    fun completeUpdate() {
        _updateDownloaded.value = false
        viewModelScope.launch {
            try {
                appUpdateManager.requestCompleteUpdate()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The next visit to the home screen finds the download again and shows the snackbar
                Logger.d(TAG, "Update not completed: ${e.message}")
            }
        }
    }

    private fun isPromptDue(info: AppUpdateInfo): Boolean =
        info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) &&
            promptRepository.lastPromptDay() != today().toString()

    override fun onCleared() {
        quietly("unregisterListener") { appUpdateManager.unregisterListener(installListener) }
    }

    private fun <T> quietly(name: String, block: () -> T): T? =
        try {
            block()
        } catch (e: Exception) {
            Logger.d(TAG, "$name failed: ${e.message}")
            null
        }

    private companion object {
        const val TAG = "AppUpdate"
    }
}
