package com.yh.fridgesoksok.presentation.home

import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.data.repository.FakeUserRepository
import com.yh.fridgesoksok.domain.usecase.GetApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetLocalApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.MarkReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateApiUsageUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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

/**
 * The one-time receipt notice (what is sent to Naver CLOVA OCR and OpenAI) that must be
 * shown before the first camera or gallery scan, once per install.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelReceiptNoticeTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakeUserRepository: FakeUserRepository

    @Before
    fun setUp() {
        fakeUserRepository = FakeUserRepository()
    }

    private fun newViewModel() = HomeViewModel(
        getLocalApiUsageUseCase = GetLocalApiUsageUseCase(fakeUserRepository),
        getApiUsageUseCase = GetApiUsageUseCase(fakeUserRepository),
        updateApiUsageUseCase = UpdateApiUsageUseCase(fakeUserRepository),
        getReceiptNoticeSeenUseCase = GetReceiptNoticeSeenUseCase(fakeUserRepository),
        markReceiptNoticeSeenUseCase = MarkReceiptNoticeSeenUseCase(fakeUserRepository)
    )

    // Collects the launch events the screen turns into the camera / photo picker
    private fun TestScope.collectLaunches(viewModel: HomeViewModel): List<ReceiptScanSource> {
        val launches = mutableListOf<ReceiptScanSource>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.receiptScanLaunch.collect { launches += it }
        }
        return launches
    }

    @Test
    fun `first camera tap shows the notice and does not open the camera`() = runTest {
        val viewModel = newViewModel()
        val launches = collectLaunches(viewModel)

        viewModel.requestReceiptScan(ReceiptScanSource.CAMERA)
        mainDispatcherRule.advance()

        assertEquals(ReceiptScanSource.CAMERA, viewModel.receiptNotice.value)
        assertTrue(launches.isEmpty())
    }

    @Test
    fun `first gallery tap shows the notice and does not open the picker`() = runTest {
        val viewModel = newViewModel()
        val launches = collectLaunches(viewModel)

        viewModel.requestReceiptScan(ReceiptScanSource.GALLERY)
        mainDispatcherRule.advance()

        assertEquals(ReceiptScanSource.GALLERY, viewModel.receiptNotice.value)
        assertTrue(launches.isEmpty())
    }

    @Test
    fun `confirming the notice opens the camera and stores it as seen`() = runTest {
        val viewModel = newViewModel()
        val launches = collectLaunches(viewModel)
        viewModel.requestReceiptScan(ReceiptScanSource.CAMERA)

        viewModel.confirmReceiptNotice()
        mainDispatcherRule.advance()

        assertNull(viewModel.receiptNotice.value)
        assertEquals(listOf(ReceiptScanSource.CAMERA), launches)
        assertTrue(fakeUserRepository.isReceiptNoticeSeen())
    }

    @Test
    fun `confirming the notice opens the photo picker when the gallery was tapped`() = runTest {
        val viewModel = newViewModel()
        val launches = collectLaunches(viewModel)
        viewModel.requestReceiptScan(ReceiptScanSource.GALLERY)

        viewModel.confirmReceiptNotice()
        mainDispatcherRule.advance()

        assertNull(viewModel.receiptNotice.value)
        assertEquals(listOf(ReceiptScanSource.GALLERY), launches)
    }

    @Test
    fun `after confirming, later taps open the camera or picker without the notice`() = runTest {
        val viewModel = newViewModel()
        val launches = collectLaunches(viewModel)
        viewModel.requestReceiptScan(ReceiptScanSource.CAMERA)
        viewModel.confirmReceiptNotice()
        mainDispatcherRule.advance()

        viewModel.requestReceiptScan(ReceiptScanSource.GALLERY)
        mainDispatcherRule.advance()
        viewModel.requestReceiptScan(ReceiptScanSource.CAMERA)
        mainDispatcherRule.advance()

        assertNull(viewModel.receiptNotice.value)
        assertEquals(
            listOf(ReceiptScanSource.CAMERA, ReceiptScanSource.GALLERY, ReceiptScanSource.CAMERA),
            launches
        )
    }

    @Test
    fun `a tap right after confirming does not show the notice even before it is stored`() = runTest {
        val viewModel = newViewModel()
        viewModel.requestReceiptScan(ReceiptScanSource.CAMERA)
        viewModel.confirmReceiptNotice()

        // No advance: the stored flag may not be written yet
        viewModel.requestReceiptScan(ReceiptScanSource.GALLERY)

        assertNull(viewModel.receiptNotice.value)
    }

    @Test
    fun `notice seen in an earlier session is not shown again`() = runTest {
        fakeUserRepository.markReceiptNoticeSeen().first()
        val viewModel = newViewModel()
        val launches = collectLaunches(viewModel)

        viewModel.requestReceiptScan(ReceiptScanSource.CAMERA)
        mainDispatcherRule.advance()

        assertNull(viewModel.receiptNotice.value)
        assertEquals(listOf(ReceiptScanSource.CAMERA), launches)
    }

    @Test
    fun `cancelling the notice opens nothing and shows it again on the next tap`() = runTest {
        val viewModel = newViewModel()
        val launches = collectLaunches(viewModel)
        viewModel.requestReceiptScan(ReceiptScanSource.CAMERA)

        viewModel.dismissReceiptNotice()
        mainDispatcherRule.advance()

        assertNull(viewModel.receiptNotice.value)
        assertTrue(launches.isEmpty())
        assertFalse(fakeUserRepository.isReceiptNoticeSeen())

        viewModel.requestReceiptScan(ReceiptScanSource.GALLERY)
        mainDispatcherRule.advance()

        assertEquals(ReceiptScanSource.GALLERY, viewModel.receiptNotice.value)
        assertTrue(launches.isEmpty())
    }
}
