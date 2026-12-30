package com.yh.fridgesoksok.presentation.share

import java.lang.ref.WeakReference
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import android.app.Application
import android.graphics.Bitmap
import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.data.repository.FakeUserRepository
import com.yh.fridgesoksok.domain.model.ApiUsage
import com.yh.fridgesoksok.domain.repository.UserRepository
import com.yh.fridgesoksok.domain.usecase.GetApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetLocalApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.MarkReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateApiUsageUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What stands between a shared picture and its scan: the scans left today, then the notice. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, manifest = Config.NONE)
class SharedPictureViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val users = FakeUserRepository()
    private val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)

    private fun usage(max: Int, used: Int) = listOf(ApiUsage("RECEIPT_OCR", max, used))
    private fun stored(max: Int, used: Int) = runBlocking { users.updateApiUsage(usage(max, used)).first() }
    private fun noticeSeen() = runBlocking { users.markReceiptNoticeSeen().first() }

    // The server's answer, next to what the phone has stored
    private fun viewModel(
        answer: Flow<Resource<List<ApiUsage>>> = flowOf(Resource.Success(usage(5, 0)))
    ): SharedPictureViewModel {
        val repository = object : UserRepository by users {
            override fun getApiUsage() = answer
        }
        val inbox = SharedPictureInbox(CoroutineScope(Dispatchers.Main))
        inbox.receive { ReceiptPictures(listOf(bitmap), ReceiptSource.SHARE) }
        mainDispatcherRule.runCurrent()
        return SharedPictureViewModel(
            inbox, GetReceiptNoticeSeenUseCase(repository), MarkReceiptNoticeSeenUseCase(repository),
            GetApiUsageUseCase(repository), UpdateApiUsageUseCase(repository), GetLocalApiUsageUseCase(repository)
        )
    }

    private fun SharedPictureViewModel.checked() = apply {
        check()
        mainDispatcherRule.advanceBy(5_000)
    }

    @Test
    fun `with the notice seen the picture goes on, once`() {
        noticeSeen()
        val viewModel = viewModel().checked()
        assertEquals(SharedPictureStep.READY, viewModel.step.value)

        assertSame(bitmap, viewModel.take()?.bitmaps?.single())

        assertNull(viewModel.step.value)
        assertNull(viewModel.pictures.value)
        viewModel.checked()
        assertNull(viewModel.step.value)
        assertNull(viewModel.take())
    }

    @Test
    fun `the notice comes first and is stored when confirmed`() {
        val viewModel = viewModel().checked()
        assertEquals(SharedPictureStep.NOTICE, viewModel.step.value)
        assertNull("nothing goes on before the answer", viewModel.take())

        viewModel.confirmNotice()
        mainDispatcherRule.runCurrent()

        assertTrue(users.isReceiptNoticeSeen())
        assertEquals(SharedPictureStep.READY, viewModel.step.value)
        assertSame(bitmap, viewModel.take()?.bitmaps?.single())
    }

    @Test
    fun `cancelling the notice lets the picture go`() {
        val viewModel = viewModel().checked()

        viewModel.letGo()
        mainDispatcherRule.runCurrent()

        assertNull(viewModel.step.value)
        assertNull(viewModel.pictures.value)
        assertFalse(users.isReceiptNoticeSeen())
    }

    @Test
    fun `checking again while the notice is open changes nothing`() {
        val viewModel = viewModel().checked().checked()

        assertEquals(SharedPictureStep.NOTICE, viewModel.step.value)
    }

    @Test
    fun `with no scans left nothing goes on and no notice is shown`() {
        val viewModel = viewModel(flowOf(Resource.Loading(), Resource.Success(usage(5, 5)))).checked()

        assertEquals(SharedPictureStep.USED_UP, viewModel.step.value)
        assertNull(viewModel.take())
        assertNull(viewModel.pictures.value)
        viewModel.usedUpShown()
        assertNull(viewModel.step.value)
    }

    @Test
    fun `the server's count is believed over the stored one`() {
        noticeSeen()
        stored(5, 5)

        assertEquals(SharedPictureStep.READY, viewModel().checked().step.value)
    }

    @Test
    fun `without an answer in time the stored count is used`() {
        noticeSeen()
        val never = flow<Resource<List<ApiUsage>>> { awaitCancellation() }
        val failed = flowOf<Resource<List<ApiUsage>>>(Resource.Error("", null, Resource.STATUS_NETWORK_ERROR))
        for (answer in listOf(never, failed)) {
            stored(5, 5)
            assertEquals(SharedPictureStep.USED_UP, viewModel(answer).checked().step.value)
            stored(5, 4)
            assertEquals(SharedPictureStep.READY, viewModel(answer).checked().step.value)
        }
    }

    @Test
    fun `an unknown count does not stop the picture`() {
        noticeSeen()
        stored(0, 0)

        assertEquals(SharedPictureStep.READY, viewModel(flowOf(Resource.Error("", null, 500))).checked().step.value)
        assertEquals(SharedPictureStep.READY, viewModel(flowOf(Resource.Success(emptyList()))).checked().step.value)
    }

    @Test
    fun `the picture is still there while the count is asked for`() {
        val viewModel = viewModel(flow { awaitCancellation() })
        viewModel.check()
        mainDispatcherRule.runCurrent()

        assertNull(viewModel.step.value)
        assertNotNull(viewModel.pictures.value)
    }

    // The view model and its inbox, the waiting picture only weakly held, checked up to the notice or READY
    private fun waiting(): Pair<SharedPictureViewModel, WeakReference<ReceiptPictures>> {
        val viewModel = viewModel().checked()
        return viewModel to WeakReference(viewModel.pictures.value!!)
    }

    private fun assertLetGo(picture: WeakReference<ReceiptPictures>) {
        repeat(20) {
            if (picture.get() == null) return
            System.gc()
            Thread.sleep(20)
        }
        assertNull("the picture is still held", picture.get())
    }

    @Test
    fun `the picture is not held after it was taken`() {
        noticeSeen()
        val (viewModel, picture) = waiting()

        viewModel.take()

        mainDispatcherRule.advanceBy(SharedPictureInbox.WAIT_LIMIT_MS)
        assertLetGo(picture)
        assertNull(viewModel.pictures.value)
    }

    @Test
    fun `the picture is not held after the notice was cancelled`() {
        val (viewModel, picture) = waiting()

        viewModel.letGo()

        mainDispatcherRule.advanceBy(SharedPictureInbox.WAIT_LIMIT_MS)
        assertLetGo(picture)
        assertNull(viewModel.pictures.value)
    }

    @Test
    fun `the picture is not held after the time limit`() {
        val (viewModel, picture) = waiting()

        mainDispatcherRule.advanceBy(SharedPictureInbox.WAIT_LIMIT_MS + 1)

        assertNull(viewModel.pictures.value)
        assertLetGo(picture)
    }
}
