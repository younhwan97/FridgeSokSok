package com.yh.fridgesoksok.presentation.upload

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.common.SessionEvents
import com.yh.fridgesoksok.domain.model.Receipt
import com.yh.fridgesoksok.domain.repository.FoodRepository
import com.yh.fridgesoksok.domain.repository.UserRepository
import com.yh.fridgesoksok.domain.usecase.AddFoodsUseCase
import com.yh.fridgesoksok.domain.usecase.LoadUserUseCase
import com.yh.fridgesoksok.domain.usecase.UploadReceiptImageUseCase
import com.yh.fridgesoksok.presentation.Screen
import com.yh.fridgesoksok.presentation.SharedViewModel
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import com.yh.fridgesoksok.presentation.share.sharedPictures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.lang.reflect.Proxy

/**
 * The real upload screen after a scan that failed, by where the picture came from.
 * No server and no photo picker: the scan's answers and the picked picture are made up.
 */
@RunWith(AndroidJUnit4::class)
class UploadScanFailureScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private var answer: Resource<List<Receipt>> = Resource.Success(emptyList())
    // A scan that is still running
    private var pending = CompletableDeferred(Unit)
    private val scans = mutableListOf<List<ByteArray>>()
    // The first picture of each scan
    private val sentPictures get() = scans.map { it.first() }

    private val foods = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(FoodRepository::class.java)
    ) { _, method, args ->
        check(method.name == "uploadReceiptImages") { "unexpected call: ${method.name}" }
        @Suppress("UNCHECKED_CAST")
        scans += args[0] as List<ByteArray>
        flow {
            pending.await()
            emit(answer)
        }
    } as FoodRepository

    private val users = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(UserRepository::class.java)
    ) { _, method, _ -> error("unexpected call: ${method.name}") } as UserRepository

    private var pickedPictures: List<Uri> = emptyList()
    private var pickerOpened = 0
    private val picker = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?
            ) {
                check(contract is ActivityResultContracts.PickMultipleVisualMedia) { "unexpected launch: $contract" }
                pickerOpened++
                dispatchResult(requestCode, pickedPictures)
            }
        }
    }

    private fun picture(size: Int) = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)

    /** Opens the upload screen from the screen before it, as the camera and home screens do. */
    private fun scan(source: ReceiptSource, vararg pictures: Bitmap = arrayOf(picture(4))) {
        val sharedViewModel = SharedViewModel(SessionEvents())
        val uploadViewModel = UploadViewModel(
            LoadUserUseCase(users), AddFoodsUseCase(foods), UploadReceiptImageUseCase(foods),
            object : ScanFailureReporter {
                override fun report(outcome: String, httpStatus: Int?) = Unit
            }
        )
        var opened = false
        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                val navController = rememberNavController()
                NavHost(navController, startDestination = BEFORE) {
                    composable(BEFORE) {
                        Text(BEFORE)
                        LaunchedEffect(Unit) {
                            if (!opened) {
                                opened = true
                                sharedViewModel.setReceipt(
                                    ReceiptPictures(pictures.toList(), source, notOpened = if (pictures.isEmpty()) 1 else 0)
                                )
                                navController.navigate(Screen.UploadScreen.route)
                            }
                        }
                    }
                    composable(Screen.UploadScreen.route) {
                        UploadScreen(navController, sharedViewModel, sharedPictures(), uploadViewModel)
                    }
                }
            }
        }
    }

    private fun isShown(text: String) =
        composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    // A failure line is shown with its second sentence on a new line; buttons have one sentence and stay as they are
    private fun waitFor(@StringRes text: Int) =
        composeTestRule.waitUntil(5_000) { isShown(context.getString(text).withSentenceBreak()) }

    private fun tap(@StringRes text: Int) =
        composeTestRule.onNodeWithText(context.getString(text)).performClick()

    private fun assertAbsent(@StringRes text: Int) = assertFalse(isShown(context.getString(text).withSentenceBreak()))

    private fun top(@StringRes text: Int) =
        composeTestRule.onNodeWithText(context.getString(text)).getUnclippedBoundsInRoot().top

    @Test
    fun a_photo_that_read_nothing_is_taken_again_on_the_screen_it_came_from() {
        scan(ReceiptSource.CAMERA)
        waitFor(R.string.error_receipt_recognition_failed)
        assertAbsent(R.string.button_receipt_pick_another)
        assertTrue("다시 찍기 is above 다시 시도", top(R.string.button_receipt_retake) < top(R.string.button_retry))

        tap(R.string.button_receipt_retake)

        composeTestRule.waitUntil(5_000) { isShown(BEFORE) }
        assertEquals(1, sentPictures.size)
    }

    @Test
    fun a_photo_that_read_nothing_can_still_be_sent_again() {
        scan(ReceiptSource.CAMERA)
        waitFor(R.string.button_retry)

        tap(R.string.button_retry)

        composeTestRule.waitUntil(5_000) { sentPictures.size == 2 }
        assertTrue(sentPictures[0].contentEquals(sentPictures[1]))
    }

    @Test
    fun a_photo_that_could_not_be_prepared_is_only_taken_again() {
        scan(ReceiptSource.CAMERA, pictures = emptyArray())
        waitFor(R.string.error_receipt_recognition_failed)
        assertAbsent(R.string.button_retry)

        tap(R.string.button_receipt_retake)

        composeTestRule.waitUntil(5_000) { isShown(BEFORE) }
        assertEquals(0, sentPictures.size)
    }

    @Test
    fun a_picked_picture_that_read_nothing_is_swapped_for_another_one() {
        val file = File(context.cacheDir, "another-picture.png")
        file.outputStream().use { picture(64).compress(Bitmap.CompressFormat.PNG, 100, it) }
        pickedPictures = listOf(Uri.fromFile(file))

        scan(ReceiptSource.GALLERY)
        waitFor(R.string.error_picture_recognition_failed)
        assertAbsent(R.string.button_retry)
        assertAbsent(R.string.button_receipt_retake)

        tap(R.string.button_receipt_pick_another)

        composeTestRule.waitUntil(5_000) { sentPictures.size == 2 }
        assertEquals(1, pickerOpened)
        assertFalse("another picture is sent", sentPictures[0].contentEquals(sentPictures[1]))
        // The new picture also came from the picker
        waitFor(R.string.error_picture_recognition_failed)
    }

    @Test
    fun a_picked_file_that_is_no_picture_keeps_the_failure_and_sends_nothing() {
        val file = File(context.cacheDir, "no-picture.png").apply { writeText("not a picture") }
        pickedPictures = listOf(Uri.fromFile(file))
        // Without a connection first, so that the line has to change
        answer = Resource.Error("", null, Resource.STATUS_NETWORK_ERROR)
        scan(ReceiptSource.GALLERY)
        waitFor(R.string.error_network)
        answer = Resource.Success(emptyList())
        tap(R.string.button_retry)
        waitFor(R.string.button_receipt_pick_another)

        tap(R.string.button_receipt_pick_another)
        composeTestRule.waitForIdle()

        waitFor(R.string.error_picture_recognition_failed)
        assertEquals("only the first picture was sent, twice", 2, sentPictures.size)
    }

    @Test
    fun closing_the_picker_leaves_the_failure_on_screen() {
        scan(ReceiptSource.GALLERY)
        waitFor(R.string.button_receipt_pick_another)

        tap(R.string.button_receipt_pick_another)
        composeTestRule.waitForIdle()

        assertEquals(1, pickerOpened)
        assertEquals(1, sentPictures.size)
        assertTrue(isShown(context.getString(R.string.error_picture_recognition_failed).withSentenceBreak()))
    }

    @Test
    fun without_a_connection_a_picked_picture_is_sent_again() {
        answer = Resource.Error("", null, Resource.STATUS_NETWORK_ERROR)
        scan(ReceiptSource.GALLERY)
        waitFor(R.string.error_network)
        assertAbsent(R.string.button_receipt_pick_another)

        tap(R.string.button_retry)

        composeTestRule.waitUntil(5_000) { sentPictures.size == 2 }
        assertEquals(0, pickerOpened)
    }

    @Test
    fun without_a_connection_all_pictures_of_the_scan_are_sent_again() {
        answer = Resource.Error("", null, Resource.STATUS_NETWORK_ERROR)
        scan(ReceiptSource.GALLERY, picture(4), picture(16), picture(64))
        waitFor(R.string.error_network)

        tap(R.string.button_retry)

        composeTestRule.waitUntil(5_000) { scans.size == 2 }
        assertEquals(3, scans[0].size)
        assertEquals(3, scans[1].size)
        assertTrue(scans[0].zip(scans[1]).all { (first, second) -> first.contentEquals(second) })
    }

    @Test
    fun of_several_picked_files_the_one_that_is_no_picture_is_named_and_the_others_are_sent() {
        pickedPictures = listOf(16, 32).map { size ->
            File(context.cacheDir, "picked-$size.png").also { file ->
                file.outputStream().use { picture(size).compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }.plus(File(context.cacheDir, "no-picture.png").apply { writeText("not a picture") }).map { Uri.fromFile(it) }
        scan(ReceiptSource.GALLERY)
        waitFor(R.string.button_receipt_pick_another)

        pending = CompletableDeferred()
        tap(R.string.button_receipt_pick_another)

        composeTestRule.waitUntil(5_000) { scans.size == 2 }
        assertEquals(2, scans[1].size)
        composeTestRule.waitUntil(5_000) {
            isShown(context.getString(R.string.info_pictures_not_opened, 1).withSentenceBreak())
        }
    }

    @Test
    fun after_a_server_fault_a_photo_is_sent_again() {
        answer = Resource.Error("", null, 500)
        scan(ReceiptSource.CAMERA)
        waitFor(R.string.error_server)
        assertAbsent(R.string.button_receipt_retake)

        tap(R.string.button_retry)

        composeTestRule.waitUntil(5_000) { sentPictures.size == 2 }
    }

    private companion object {
        const val BEFORE = "the screen before"
    }
}
