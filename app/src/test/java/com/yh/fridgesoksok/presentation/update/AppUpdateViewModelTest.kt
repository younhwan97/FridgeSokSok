package com.yh.fridgesoksok.presentation.update

import android.app.Application
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.domain.repository.AppUpdatePromptRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The home screen's update prompt on Play's FakeAppUpdateManager: Play's dialog at most once a day
 * when an update is available, the restart snackbar when it is downloaded, nothing otherwise.
 *
 * Runs on Robolectric (the only test that does): the fake decides which update types are allowed by the
 * PendingIntents it builds, and the stub android.jar of plain unit tests gives it none.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, manifest = Config.NONE)
@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakePromptRepository : AppUpdatePromptRepository {
        var day: String? = null
        override fun lastPromptDay(): String? = day
        override fun savePromptDay(day: String) {
            this.day = day
        }
    }

    // What the screen passes to Play; the fake manager never launches it
    private val launcher = object : ActivityResultLauncher<IntentSenderRequest>() {
        override val contract: ActivityResultContract<IntentSenderRequest, *>
            get() = error("not used")

        override fun launch(input: IntentSenderRequest, options: ActivityOptionsCompat?) = Unit
        override fun unregister() = Unit
    }

    private lateinit var play: FakeAppUpdateManager
    private lateinit var prompts: FakePromptRepository
    private var today = LocalDate.of(2026, 12, 22)

    @Before
    fun setUp() {
        play = FakeAppUpdateManager(RuntimeEnvironment.getApplication())
        prompts = FakePromptRepository()
    }

    private fun newViewModel(manager: AppUpdateManager = play) =
        AppUpdateViewModel(manager, prompts).also { it.today = { today } }

    // The screen's part: show Play's dialog for every prompt it is handed
    private fun TestScope.showDialogOnPrompt(viewModel: AppUpdateViewModel): List<Boolean> {
        val shown = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.updatePrompt.collect { shown += viewModel.startUpdate(it, launcher) }
        }
        return shown
    }

    private fun AppUpdateViewModel.openHome() {
        onHomeOpened()
        mainDispatcherRule.advance()
    }

    @Test
    fun `an available update shows Play's flexible dialog and no snackbar`() = runTest {
        play.setUpdateAvailable(27, AppUpdateType.FLEXIBLE)
        val viewModel = newViewModel()
        val shown = showDialogOnPrompt(viewModel)

        viewModel.openHome()

        assertEquals(listOf(true), shown)
        assertTrue(play.isConfirmationDialogVisible)
        assertFalse("never the blocking flow", play.isImmediateFlowVisible)
        assertEquals(AppUpdateType.FLEXIBLE, play.typeForUpdateInProgress)
        assertEquals("2026-12-22", prompts.day)
        assertFalse(viewModel.updateDownloaded.value)
    }

    @Test
    fun `the dialog is shown once a day, and again the next day`() = runTest {
        play.setUpdateAvailable(27, AppUpdateType.FLEXIBLE)
        val viewModel = newViewModel()
        val shown = showDialogOnPrompt(viewModel)

        viewModel.openHome()
        play.userRejectsUpdate()
        assertFalse(play.isConfirmationDialogVisible)

        viewModel.openHome()
        viewModel.openHome()
        assertEquals("the same day: asked once", listOf(true), shown)
        assertFalse(play.isConfirmationDialogVisible)

        // A new view model (the app was closed and opened) still knows the day
        val reopened = newViewModel()
        val shownAgain = showDialogOnPrompt(reopened)
        reopened.openHome()
        assertEquals(emptyList<Boolean>(), shownAgain)

        today = today.plusDays(1)
        viewModel.openHome()
        assertEquals(listOf(true, true), shown)
        assertTrue(play.isConfirmationDialogVisible)
        assertEquals("2026-12-23", prompts.day)
    }

    @Test
    fun `a prompt the screen cannot show does not use up the day`() = runTest {
        play.setUpdateAvailable(27, AppUpdateType.FLEXIBLE)
        val viewModel = newViewModel()

        // Nobody collects: the home screen was left (receipt scan) before Play answered
        viewModel.openHome()
        assertNull(prompts.day)
        assertFalse(play.isConfirmationDialogVisible)

        val shown = showDialogOnPrompt(viewModel)
        viewModel.openHome()
        assertEquals(listOf(true), shown)
    }

    @Test
    fun `a finished download shows the snackbar and its action completes the update`() = runTest {
        play.setUpdateAvailable(27, AppUpdateType.FLEXIBLE)
        val viewModel = newViewModel()
        showDialogOnPrompt(viewModel)
        viewModel.openHome()

        play.userAcceptsUpdate()
        play.downloadStarts()
        assertFalse("not while it downloads", viewModel.updateDownloaded.value)

        play.downloadCompletes()
        assertTrue(viewModel.updateDownloaded.value)

        viewModel.completeUpdate()
        mainDispatcherRule.advance()
        assertFalse(viewModel.updateDownloaded.value)
        assertTrue("Play installs and restarts", play.isInstallSplashScreenVisible)
    }

    @Test
    fun `a download that finished while the app was away shows the snackbar on the next visit, without a dialog`() = runTest {
        play.setUpdateAvailable(27, AppUpdateType.FLEXIBLE)
        val first = newViewModel()
        showDialogOnPrompt(first)
        first.openHome()
        play.userAcceptsUpdate()
        play.downloadStarts()
        play.downloadCompletes()

        today = today.plusDays(1)
        val viewModel = newViewModel()
        val shown = showDialogOnPrompt(viewModel)
        assertFalse(viewModel.updateDownloaded.value)
        viewModel.openHome()

        assertTrue(viewModel.updateDownloaded.value)
        assertEquals(emptyList<Boolean>(), shown)
    }

    @Test
    fun `no update shows nothing`() = runTest {
        play.setUpdateNotAvailable()
        val viewModel = newViewModel()
        val shown = showDialogOnPrompt(viewModel)

        viewModel.openHome()

        assertEquals(emptyList<Boolean>(), shown)
        assertFalse(play.isConfirmationDialogVisible)
        assertFalse(viewModel.updateDownloaded.value)
        assertNull(prompts.day)
    }

    @Test
    fun `an update that only allows the blocking flow shows nothing`() = runTest {
        play.setUpdateAvailable(27, AppUpdateType.IMMEDIATE)
        val viewModel = newViewModel()
        val shown = showDialogOnPrompt(viewModel)

        viewModel.openHome()

        assertEquals(emptyList<Boolean>(), shown)
        assertFalse(play.isImmediateFlowVisible)
        assertNull(prompts.day)
    }

    @Test
    fun `without Play the check fails silently and can be tried again`() = runTest {
        // What Play's library does without the Play Store, offline, or for an app not installed from Play
        val noPlay = object : AppUpdateManager by play {
            override fun getAppUpdateInfo(): Task<AppUpdateInfo> = Tasks.forException(IllegalStateException("no Play"))
            override fun registerListener(listener: InstallStateUpdatedListener) = error("no Play")
            override fun unregisterListener(listener: InstallStateUpdatedListener) = error("no Play")
            override fun completeUpdate(): Task<Void> = Tasks.forException(IllegalStateException("no Play"))
            override fun startUpdateFlowForResult(
                info: AppUpdateInfo,
                launcher: ActivityResultLauncher<IntentSenderRequest>,
                options: AppUpdateOptions
            ): Boolean = error("no Play")
        }
        val viewModel = newViewModel(noPlay)
        val shown = showDialogOnPrompt(viewModel)

        viewModel.openHome()
        viewModel.openHome()
        viewModel.completeUpdate()
        mainDispatcherRule.advance()

        assertEquals(emptyList<Boolean>(), shown)
        assertFalse(viewModel.updateDownloaded.value)
        assertNull(prompts.day)
    }
}
