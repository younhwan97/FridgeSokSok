package com.yh.fridgesoksok.presentation.home

import android.app.Application
import android.content.Context
import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.data.impl.UserRepositoryImpl
import com.yh.fridgesoksok.data.remote.RemoteUserDataSource
import com.yh.fridgesoksok.domain.usecase.GetApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetLocalApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.MarkReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateApiUsageUseCase
import com.yh.fridgesoksok.local.impl.LocalUserDataSourceImpl
import com.yh.fridgesoksok.local.security.TokenCipher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

/**
 * The scan notice against what the phone has really stored (SharedPreferences on Robolectric).
 * Its text changed, so a phone that confirmed the earlier text is shown the new one once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, manifest = Config.NONE)
class ReceiptNoticeStoredTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val context: Context = RuntimeEnvironment.getApplication()

    private val plainCipher = object : TokenCipher {
        override fun encrypt(plain: String) = plain
        override fun decrypt(stored: String): String? = stored
    }

    private val noServer = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(RemoteUserDataSource::class.java)
    ) { _, method, _ -> error("unexpected call: ${method.name}") } as RemoteUserDataSource

    private val localUser = LocalUserDataSourceImpl(context, plainCipher)

    /** What an earlier version left behind when its notice was confirmed. */
    private fun confirmedInAnEarlierVersion() {
        context.getSharedPreferences("user_info", Context.MODE_PRIVATE)
            .edit().putBoolean("receiptNoticeSeen", true).commit()
    }

    /** A fresh start of the app: nothing is remembered but what is stored. */
    private fun startApp(): HomeViewModel {
        val users = UserRepositoryImpl(LocalUserDataSourceImpl(context, plainCipher), noServer)
        return HomeViewModel(
            getLocalApiUsageUseCase = GetLocalApiUsageUseCase(users),
            getApiUsageUseCase = GetApiUsageUseCase(users),
            updateApiUsageUseCase = UpdateApiUsageUseCase(users),
            getReceiptNoticeSeenUseCase = GetReceiptNoticeSeenUseCase(users),
            markReceiptNoticeSeenUseCase = MarkReceiptNoticeSeenUseCase(users)
        )
    }

    private fun TestScope.collectLaunches(viewModel: HomeViewModel): List<ReceiptScanSource> {
        val launches = mutableListOf<ReceiptScanSource>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.receiptScanLaunch.collect { launches += it }
        }
        return launches
    }

    private fun TestScope.shownOnceThenNotAgain(source: ReceiptScanSource) {
        confirmedInAnEarlierVersion()
        val updated = startApp()
        val launches = collectLaunches(updated)

        updated.requestReceiptScan(source)
        mainDispatcherRule.advance()
        assertEquals(source, updated.receiptNotice.value)
        assertTrue(launches.isEmpty())

        updated.confirmReceiptNotice()
        mainDispatcherRule.advance()
        assertEquals(listOf(source), launches)

        val nextStart = startApp()
        val nextLaunches = collectLaunches(nextStart)
        ReceiptScanSource.entries.forEach {
            nextStart.requestReceiptScan(it)
            mainDispatcherRule.advance()
            assertNull(nextStart.receiptNotice.value)
        }
        assertEquals(ReceiptScanSource.entries.toList(), nextLaunches)
    }

    @Test
    fun `confirmed in an earlier version, the notice comes once before the camera and then not again`() =
        runTest { shownOnceThenNotAgain(ReceiptScanSource.CAMERA) }

    @Test
    fun `confirmed in an earlier version, the notice comes once before the gallery and then not again`() =
        runTest { shownOnceThenNotAgain(ReceiptScanSource.GALLERY) }

    @Test
    fun `cancelled after an update, it opens nothing and comes again on the next start`() = runTest {
        confirmedInAnEarlierVersion()
        val updated = startApp()
        val launches = collectLaunches(updated)
        updated.requestReceiptScan(ReceiptScanSource.GALLERY)

        updated.dismissReceiptNotice()
        mainDispatcherRule.advance()
        assertTrue(launches.isEmpty())

        val nextStart = startApp()
        nextStart.requestReceiptScan(ReceiptScanSource.CAMERA)
        assertEquals(ReceiptScanSource.CAMERA, nextStart.receiptNotice.value)
    }

    @Test
    fun `signing out does not bring the notice back`() = runTest {
        val viewModel = startApp()
        viewModel.requestReceiptScan(ReceiptScanSource.CAMERA)
        viewModel.confirmReceiptNotice()
        mainDispatcherRule.advance()

        localUser.clearUser()

        assertTrue(localUser.isReceiptNoticeSeen())
    }
}
