package com.yh.fridgesoksok.presentation.upload

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.common.SessionEvents
import com.yh.fridgesoksok.domain.model.DateBasis
import com.yh.fridgesoksok.domain.model.Receipt
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.domain.repository.FoodRepository
import com.yh.fridgesoksok.domain.repository.UserRepository
import com.yh.fridgesoksok.domain.usecase.AddFoodsUseCase
import com.yh.fridgesoksok.domain.usecase.LoadUserUseCase
import com.yh.fridgesoksok.domain.usecase.UploadReceiptImageUseCase
import com.yh.fridgesoksok.presentation.SharedViewModel
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import com.yh.fridgesoksok.presentation.share.sharedPictures
import com.yh.fridgesoksok.presentation.common.extension.keepLastWordsTogether
import com.yh.fridgesoksok.presentation.model.monthAndDay
import com.yh.fridgesoksok.presentation.theme.FridgeSokSokTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.Proxy
import java.time.LocalDate

/** The upload list on a 360dp phone after a scan, with and without the day the order arrived. The answers are made up. */
@RunWith(AndroidJUnit4::class)
class UploadCountStartScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today = LocalDate.now()

    private fun item(name: String, hours: Int?, receivedOn: LocalDate?, basis: DateBasis? = null) = Receipt(
        id = 1, itemName = name, expirationDescription = "", foodType = "", shelfLifeHours = hours, categoryId = 1,
        count = 1, dateBasis = basis, storage = Storage.FRIDGE, receivedOn = receivedOn
    )

    private fun scan(vararg items: Receipt, fontScale: Float = 1f): UploadViewModel {
        val foods = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(FoodRepository::class.java)
        ) { _, method, _ ->
            check(method.name == "uploadReceiptImages") { "unexpected call: ${method.name}" }
            flowOf(Resource.Success(items.toList()))
        } as FoodRepository
        val users = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(UserRepository::class.java)
        ) { _, method, _ -> error("unexpected call: ${method.name}") } as UserRepository
        val sharedViewModel = SharedViewModel(SessionEvents())
        sharedViewModel.setReceipt(ReceiptPictures(listOf(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)), ReceiptSource.GALLERY))
        val viewModel = UploadViewModel(
            LoadUserUseCase(users), AddFoodsUseCase(foods), UploadReceiptImageUseCase(foods),
            object : ScanFailureReporter {
                override fun report(outcome: String, httpStatus: Int?) = Unit
            }
        )
        composeTestRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                FridgeSokSokTheme {
                    Box(Modifier.requiredWidth(360.dp).fillMaxHeight().testTag(SCREEN)) {
                        val navController = rememberNavController()
                        NavHost(navController, startDestination = "upload") {
                            composable("upload") { UploadScreen(navController, sharedViewModel, sharedPictures(), viewModel) }
                        }
                    }
                }
            }
        }
        composeTestRule.waitUntil(5_000) { isShown(items.first().itemName) }
        return viewModel
    }

    private fun isShown(text: String) = composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    // "날짜 확인" and "포장 확인" are shown with a space that does not break
    private fun dateLine(@StringRes id: Int, day: LocalDate) = text(id, day.format(DateFormatter.yyyyMMddDot))
        .let { if (id == R.string.upload_expiry) it else it.keepLastWordsTogether() }
    private fun addButton() = composeTestRule.onNodeWithText(text(R.string.button_add))

    private fun layoutOf(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeTestRule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    @Test
    fun a_past_date_waits_for_a_look_and_counting_from_today_lifts_it() {
        val arrival = today.minusDays(4)
        scan(item("닭가슴살", 24, arrival))
        composeTestRule.onNodeWithText(text(R.string.upload_count_start_label)).assertExists()
        composeTestRule.onNodeWithText(text(R.string.upload_count_start_arrival_day, arrival.monthAndDay())).assertIsSelected()
        assertTrue(isShown(dateLine(R.string.upload_expiry_date_check, today.minusDays(3))))
        addButton().assertIsNotEnabled()

        composeTestRule.onNodeWithText(text(R.string.upload_count_start_today)).performClick()

        composeTestRule.onNodeWithText(text(R.string.upload_count_start_today)).assertIsSelected()
        assertTrue(isShown(dateLine(R.string.upload_expiry, today.plusDays(1))))
        addButton().assertIsEnabled()
    }

    @Test
    fun two_arrival_days_are_not_named() {
        scan(item("두부", 240, today.minusDays(4)), item("콩나물", 240, today.minusDays(2)))

        assertTrue(isShown(text(R.string.upload_count_start_arrival)))
    }

    @Test
    fun a_paper_receipt_shows_no_choice() {
        scan(item("두부", 240, null))

        assertFalse(isShown(text(R.string.upload_count_start_label)))
        assertFalse(isShown(text(R.string.upload_count_start_today)))
        assertTrue(isShown(dateLine(R.string.upload_expiry, today.plusDays(10))))
        addButton().assertIsEnabled()
    }

    @Test
    fun at130PercentFontSize_the_date_line_and_the_choice_are_whole() {
        val arrival = LocalDate.now().minusDays(1)
        scan(item("서울우유", 3360, arrival, DateBasis.LABEL), fontScale = 1.3f)

        val line = layoutOf(dateLine(R.string.upload_expiry_max_check, arrival.plusDays(140)))
        assertFalse("the date line is cut", line.isLineEllipsized(line.lineCount - 1))
        listOf(text(R.string.upload_count_start_arrival_day, arrival.monthAndDay()), text(R.string.upload_count_start_today))
            .forEach {
                val layout = layoutOf(it)
                assertEquals("lines of $it", 1, layout.lineCount)
                assertTrue("$it is cut", layout.multiParagraph.height <= layout.size.height + 1)
            }
    }

    @Test
    fun the_message_keeps_clear_of_the_screen_edges_and_the_button() {
        scan(item("삼다수", null, null))
        // Its second sentence starts on a new line
        val message = text(R.string.error_expiry_input_required).withSentenceBreak()
        composeTestRule.waitUntil(5_000) { isShown(message) }

        val screen = composeTestRule.onNodeWithTag(SCREEN).getUnclippedBoundsInRoot()
        val shown = composeTestRule.onNodeWithText(message).getUnclippedBoundsInRoot()
        // 16dp beside the pill and 16dp inside it
        assertTrue(shown.left - screen.left >= 31.dp)
        assertTrue(screen.right - shown.right >= 31.dp)
        // 8dp between the pill (8dp below its text) and the button
        val button = composeTestRule.onNode(hasText(text(R.string.button_add)) and hasClickAction()).getUnclippedBoundsInRoot()
        assertTrue("the pill ends ${button.top - shown.bottom - 8.dp} above the button", button.top - shown.bottom >= 15.dp)
    }

    private companion object {
        const val SCREEN = "screen"
    }
}
