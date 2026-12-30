package com.yh.fridgesoksok.presentation

import android.app.Application
import android.graphics.Bitmap
import com.yh.fridgesoksok.common.SessionEvents
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The picture handed to the upload screen carries where it came from (Robolectric: a real Bitmap). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, manifest = Config.NONE)
class SharedViewModelReceiptTest {

    private val viewModel = SharedViewModel(SessionEvents())
    private val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)

    @Test
    fun `a receipt keeps its picture and its source until it is cleared`() {
        for (source in ReceiptSource.entries) {
            viewModel.setReceipt(ReceiptPictures(listOf(bitmap), source))

            assertSame(bitmap, viewModel.receipt.value?.bitmaps?.single())
            assertEquals(source, viewModel.receipt.value?.source)
        }

        viewModel.clearReceipt()
        assertNull(viewModel.receipt.value)
    }
}
