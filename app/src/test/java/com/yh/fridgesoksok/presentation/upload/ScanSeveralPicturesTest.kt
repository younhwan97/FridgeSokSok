package com.yh.fridgesoksok.presentation.upload

import android.app.Application
import android.graphics.Bitmap
import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.data.repository.FakeFoodRepository
import com.yh.fridgesoksok.data.repository.FakeUserRepository
import com.yh.fridgesoksok.domain.model.Receipt
import com.yh.fridgesoksok.domain.usecase.AddFoodsUseCase
import com.yh.fridgesoksok.domain.usecase.LoadUserUseCase
import com.yh.fridgesoksok.domain.usecase.UploadReceiptImageUseCase
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Up to three pictures as one scan, from the opened pictures to the request, with real bitmaps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, manifest = Config.NONE)
class ScanSeveralPicturesTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val foods = FakeFoodRepository().apply { setReceipts(listOf(Receipt(1, "두부", "", "", 240, 17, 1))) }
    private val viewModel = UploadViewModel(
        LoadUserUseCase(FakeUserRepository()), AddFoodsUseCase(foods), UploadReceiptImageUseCase(foods),
        object : ScanFailureReporter {
            override fun report(outcome: String, httpStatus: Int?) = Unit
        }
    )

    // Different sizes tell the pictures apart
    private fun bitmaps(count: Int) = List(count) { Bitmap.createBitmap(10 + it, 20, Bitmap.Config.ARGB_8888) }

    // The pictures are made ready on another thread
    private fun scan(pictures: ReceiptPictures) {
        viewModel.uploadReceiptImages(pictures)
        waitUntilDone()
    }

    private fun waitUntilDone() {
        val end = System.currentTimeMillis() + 5_000
        do {
            mainDispatcherRule.runCurrent()
            if (viewModel.state.value == UploadState.Success) return
            Thread.sleep(5)
        } while (System.currentTimeMillis() < end)
        throw AssertionError("the scan did not end: ${viewModel.state.value}")
    }

    private fun messages(): List<SkippedPictures> {
        val seen = mutableListOf<SkippedPictures>()
        val collecting = CoroutineScope(Dispatchers.Main).launch { viewModel.skippedPictures.collect { seen += it } }
        mainDispatcherRule.runCurrent()
        collecting.cancel()
        return seen
    }

    @Test
    fun `one, two and three pictures are one scan and one list, and each can be looked at`() {
        for (count in 1..3) {
            val bitmaps = bitmaps(count)

            scan(ReceiptPictures(bitmaps, ReceiptSource.GALLERY))

            assertEquals(count, foods.lastUploadedImages.size)
            assertEquals("one request each time", count, foods.receiptUploadCount)
            assertEquals(count, viewModel.newFoods.value.size)
            assertEquals(bitmaps.map { it.width }, viewModel.receiptPreviews.value.map { it.width })
        }
        assertTrue("nothing was left out", messages().isEmpty())
    }

    @Test
    fun `trying again sends all of them`() {
        foods.receiptUploadError = Resource.STATUS_NETWORK_ERROR
        scan(ReceiptPictures(bitmaps(3), ReceiptSource.SHARE))
        assertEquals(ScanFailure.NETWORK, viewModel.scanFailure.value)
        val sent = foods.lastUploadedImages
        assertEquals(3, sent.size)

        foods.receiptUploadError = null
        viewModel.retryScan()
        waitUntilDone()

        assertEquals(2, foods.receiptUploadCount)
        assertEquals(3, foods.lastUploadedImages.size)
        sent.zip(foods.lastUploadedImages).forEach { (first, second) -> assertSame(first, second) }
        assertEquals(3, viewModel.receiptPreviews.value.size)
        assertFalse(viewModel.canRetryScan.value)
    }

    @Test
    fun `what was left out is told once, also when the screen comes later`() {
        scan(ReceiptPictures(bitmaps(2), ReceiptSource.SHARE, notOpened = 1, isCut = true))

        assertEquals(listOf(SkippedPictures(isCut = true, notOpened = 1)), messages())
        assertTrue(messages().isEmpty())
        assertEquals(2, foods.lastUploadedImages.size)
    }

    @Test
    fun `without any picture that opens nothing is sent and the failure line is the only word`() {
        scan(ReceiptPictures(emptyList(), ReceiptSource.SHARE, notOpened = 3, isCut = true))

        assertEquals(ScanFailure.EMPTY, viewModel.scanFailure.value)
        assertEquals(0, foods.receiptUploadCount)
        assertTrue(messages().isEmpty())
    }

    @Test
    fun `a picture there is no memory for is left out and told, the others are sent`() {
        val ready = bitmaps(3).readyForScan {
            if (it.width == 11) throw OutOfMemoryError() else ReadyPicture(byteArrayOf(it.width.toByte()), it)
        }

        assertEquals(listOf(10, 12), ready.map { it.image.single().toInt() })
    }
}
