package com.yh.fridgesoksok.presentation.share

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
    private var answer = CompletableDeferred<Unit>().apply { complete(Unit) }

    private val foods = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(FoodRepository::class.java)
    ) { _, method, _ ->
        check(method.name == "uploadReceiptImage") { "unexpected call: ${method.name}" }
        val scan = ++sent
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
                        sharedViewModel.setReceipt(it.bitmap, it.source)
                        navController.navigate(Screen.UploadScreen.route)
                    }
                }
                composable(Screen.UploadScreen.route) {
                    UploadScreen(navController, sharedViewModel, sharedPictures, uploadViewModel)
                }
            }
        }
    }

    private fun share() = inbox.receive { Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888) }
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
        assertNull(inbox.picture.value)
    }

    @Test
    fun signed_out_the_picture_waits_for_the_sign_in_and_the_notice() {
        share()
        open(LOGIN, sharedPictures(inbox, noticeSeen = false))
        waitFor(LOGIN)
        composeTestRule.waitUntil(5_000) { inbox.picture.value != null }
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
        assertNull(inbox.picture.value)
    }

    @Test
    fun with_no_scans_left_the_menu_s_words_are_shown_and_nothing_is_sent() {
        share()
        open(HOME, sharedPictures(inbox, scansLeft = 0))

        waitFor(text(R.string.quota_used_up))

        assertEquals(0, sent)
        assertNull(inbox.picture.value)
    }

    @Test
    fun a_picture_that_cannot_be_opened_ends_in_the_failure_line() {
        inbox.receive { null }
        open(HOME, sharedPictures(inbox))

        waitFor(text(R.string.error_picture_recognition_failed).withSentenceBreak())

        composeTestRule.onNodeWithText(text(R.string.button_receipt_pick_another)).assertExists()
        assertEquals(0, sent)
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
        composeTestRule.waitUntil(5_000) { inbox.picture.value != null }
        composeTestRule.waitForIdle()
        assertEquals(2, sent)
        assertNotNull(inbox.picture.value)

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
