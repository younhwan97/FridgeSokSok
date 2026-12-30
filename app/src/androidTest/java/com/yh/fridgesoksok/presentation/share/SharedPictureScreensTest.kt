package com.yh.fridgesoksok.presentation.share

import com.yh.fridgesoksok.presentation.common.util.openPictures
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import org.junit.Assert.assertTrue
import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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
import com.yh.fridgesoksok.presentation.common.comp.Snackbar
import com.yh.fridgesoksok.presentation.upload.ScanFailureReporter
import com.yh.fridgesoksok.presentation.upload.UploadScreen
import com.yh.fridgesoksok.presentation.upload.UploadViewModel
import com.yh.fridgesoksok.presentation.upload.withSentenceBreak
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.Proxy

/**
 * A picture shared from another app on its way through login, home and the real upload screen.
 * The login and home screens are stand-ins, and so are the server's answers.
 */
@RunWith(AndroidJUnit4::class)
class SharedPictureScreensTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val restoration = StateRestorationTester(composeTestRule)
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val inbox = newInbox()

    private var sent = 0
    private val sentPictures = mutableListOf<Int>()
    private var answer = CompletableDeferred<Unit>().apply { complete(Unit) }

    private val foods = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(FoodRepository::class.java)
    ) { _, method, args ->
        check(method.name == "uploadReceiptImages") { "unexpected call: ${method.name}" }
        val scan = ++sent
        sentPictures += (args[0] as List<*>).size
        val pending = answer
        flow {
            emit(Resource.Loading())
            pending.await()
            emit(Resource.Success(listOf(Receipt(1, "식품$scan", "", "", 240, 1, 1))))
        }
    } as FoodRepository

    private val users = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(UserRepository::class.java)
    ) { _, method, _ -> error("unexpected call: ${method.name}") } as UserRepository

    private fun open(start: String, sharedPictures: SharedPictureViewModel) {
        val sharedViewModel = SharedViewModel(SessionEvents())
        val uploadViewModel = UploadViewModel(
            LoadUserUseCase(users), AddFoodsUseCase(foods), UploadReceiptImageUseCase(foods),
            object : ScanFailureReporter {
                override fun report(outcome: String, httpStatus: Int?) = Unit
            }
        )
        restoration.setContent {
            val navController = rememberNavController()
            NavHost(navController, startDestination = start) {
                composable(LOGIN) {
                    Text(LOGIN, Modifier.clickable { navController.navigate(HOME) { popUpTo(0) } })
                }
                composable(HOME) {
                    val messages = remember { SnackbarHostState() }
                    Column {
                        Text(HOME)
                        Snackbar(snackBarHostState = messages)
                    }
                    SharedPictureEffect(sharedPictures, enabled = true, messages) {
                        sharedViewModel.setReceipt(it)
                        navController.navigate(Screen.UploadScreen.route)
                    }
                }
                composable(Screen.UploadScreen.route) {
                    UploadScreen(navController, sharedViewModel, sharedPictures, uploadViewModel)
                }
            }
        }
    }

    private fun picture(width: Int = 4) = Bitmap.createBitmap(width, 40, Bitmap.Config.ARGB_8888)
    private fun share() = inbox.receive { ReceiptPictures(listOf(picture()), ReceiptSource.SHARE) }

    // Shared as the app takes them: numbers in place of addresses, 0 cannot be opened
    private fun shareSeveral(vararg pictures: Int) = inbox.receive { isWanted ->
        openPictures(pictures.toList(), ReceiptSource.SHARE, isWanted) { if (it == 0) null else picture(it) }
    }

    private fun isShown(text: String) = composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(text: String) = composeTestRule.waitUntil(5_000) { isShown(text) }
    private fun text(@StringRes id: Int) = context.getString(id)

    @Test
    fun signed_in_the_picture_is_scanned_once_also_after_a_rotation() {
        share()
        open(HOME, sharedPictures(inbox))
        waitFor("식품1")

        restoration.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()

        assertEquals(1, sent)
        assertNull(inbox.pictures.value)
    }

    @Test
    fun signed_out_the_picture_waits_for_the_sign_in_and_the_notice() {
        share()
        open(LOGIN, sharedPictures(inbox, noticeSeen = false))
        waitFor(LOGIN)
        composeTestRule.waitUntil(5_000) { inbox.pictures.value != null }
        assertFalse(isShown(text(R.string.dialog_receipt_notice_title)))

        composeTestRule.onNodeWithText(LOGIN).performClick()
        waitFor(text(R.string.dialog_receipt_notice_title))
        assertEquals(0, sent)

        composeTestRule.onNodeWithText(text(R.string.button_confirm)).performClick()
        waitFor("식품1")
        assertEquals(1, sent)
    }

    @Test
    fun cancelling_the_notice_sends_nothing() {
        share()
        open(HOME, sharedPictures(inbox, noticeSeen = false))
        waitFor(text(R.string.dialog_receipt_notice_title))

        composeTestRule.onNodeWithText(text(R.string.button_cancel)).performClick()
        composeTestRule.waitForIdle()

        assertFalse(isShown(text(R.string.dialog_receipt_notice_title)))
        assertEquals(0, sent)
        assertNull(inbox.pictures.value)
    }

    @Test
    fun with_no_scans_left_the_menu_s_words_are_shown_and_nothing_is_sent() {
        share()
        open(HOME, sharedPictures(inbox, scansLeft = 0))

        waitFor(text(R.string.quota_used_up))

        assertEquals(0, sent)
        assertNull(inbox.pictures.value)
    }

    @Test
    fun a_picture_that_cannot_be_opened_ends_in_the_failure_line() {
        shareSeveral(0)
        open(HOME, sharedPictures(inbox))

        waitFor(text(R.string.error_picture_recognition_failed).withSentenceBreak())

        composeTestRule.onNodeWithText(text(R.string.button_receipt_pick_another)).assertExists()
        assertEquals(0, sent)
    }

    @Test
    fun three_pictures_are_one_scan_and_each_can_be_looked_at() {
        shareSeveral(30, 60, 90)
        open(HOME, sharedPictures(inbox))
        waitFor("식품1")
        assertEquals(listOf(3), sentPictures)

        composeTestRule.onNodeWithText(context.getString(R.string.upload_view_receipts, 3)).performClick()

        for (page in 1..3) {
            waitFor(context.getString(R.string.upload_receipt_page, page, 3))
            composeTestRule.onNode(hasScrollToIndexAction() and hasAnyAncestor(isDialog()))
                .performTouchInput { swipeLeft() }
        }
        composeTestRule.waitForIdle()
        assertTrue("no page after the last", isShown(context.getString(R.string.upload_receipt_page, 3, 3)))
    }

    @Test
    fun of_four_pictures_the_first_three_are_sent_and_the_user_is_told() {
        shareSeveral(4, 5, 6, 7)
        answer = CompletableDeferred()
        open(HOME, sharedPictures(inbox))

        waitFor(context.getString(R.string.info_pictures_cut, 3).withSentenceBreak())
        answer.complete(Unit)
        waitFor("식품1")

        assertEquals(listOf(3), sentPictures)
    }

    @Test
    fun one_bad_picture_of_three_is_named_and_the_others_are_sent() {
        shareSeveral(4, 0, 6)
        answer = CompletableDeferred()
        open(HOME, sharedPictures(inbox))

        waitFor(context.getString(R.string.info_pictures_not_opened, 1).withSentenceBreak())
        answer.complete(Unit)
        waitFor("식품1")

        assertEquals(listOf(2), sentPictures)
    }

    @Test
    fun a_failure_above_a_filled_list_is_seen() {
        share()
        open(HOME, sharedPictures(inbox))
        waitFor("식품1")

        shareSeveral(0, 0)

        waitFor(text(R.string.error_picture_recognition_failed).withSentenceBreak())
        assertEquals("the list was kept", 1, sent)
    }

    @Test
    fun on_the_upload_screen_it_is_a_further_scan_that_waits_for_the_running_one() {
        share()
        open(HOME, sharedPictures(inbox))
        waitFor("식품1")

        answer = CompletableDeferred()
        share()
        composeTestRule.waitUntil(5_000) { sent == 2 }
        // The second scan is running: a third share waits
        share()
        composeTestRule.waitUntil(5_000) { inbox.pictures.value != null }
        composeTestRule.waitForIdle()
        assertEquals(2, sent)
        assertNotNull(inbox.pictures.value)

        val running = answer
        answer = CompletableDeferred<Unit>().apply { complete(Unit) }
        running.complete(Unit)

        composeTestRule.waitUntil(5_000) { sent == 3 }
        composeTestRule.waitForIdle()
        assertEquals("the list was kept", listOf(1, 2, 3).map { "식품$it" }, uploadList())
    }

    private fun uploadList() = (1..3).map { "식품$it" }.filter { name ->
        isShown(name) || runCatching {
            composeTestRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
                .performScrollToNodeWithText(name)
            isShown(name)
        }.getOrDefault(false)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performScrollToNodeWithText(text: String) =
        with(androidx.compose.ui.test.hasText(text)) { performScrollToNode(this) }

    private companion object {
        const val LOGIN = "login stand-in"
        const val HOME = "home stand-in"
    }
}
