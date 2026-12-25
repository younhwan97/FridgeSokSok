package com.yh.fridgesoksok.presentation.upload.comp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.theme.FridgeSokSokTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A food on the upload list, on a 360dp phone. */
@RunWith(AndroidJUnit4::class)
class UploadItemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var edits = 0
    private var counts = 0

    private val chicken = FoodModel(
        id = "1", fridgeId = "", itemName = "닭가슴살", expiryDate = "20261221", categoryId = 1,
        count = 2, createdAt = "20261225", needsDateCheck = true
    )

    // Its date is that of a similar product; far ahead, so that it is not past when the test runs
    private val standIn = chicken.copy(expiryDate = "20991226", needsDateCheck = false, dateStandIn = true)

    private fun show(fontScale: Float = 1f, vararg foods: FoodModel = arrayOf(chicken)) = composeTestRule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            FridgeSokSokTheme {
                Column(Modifier.requiredWidth(328.dp).verticalScroll(rememberScrollState()).testTag(CARD)) {
                    foods.forEach { food ->
                        UploadItem(
                            food = food,
                            onDelete = {}, onIncrease = { counts++ }, onDecrease = { counts++ }, onEdit = { edits++ }
                        )
                    }
                }
            }
        }
    }

    private fun tapAt(x: Dp, y: Dp) = composeTestRule.onNodeWithTag(CARD).performTouchInput {
        click(Offset(x.toPx(), y.toPx()))
    }

    private fun layoutOf(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeTestRule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    @Test
    fun a_tap_on_the_picture_or_the_name_or_the_date_opens_the_edit_screen() {
        show()
        val card = composeTestRule.onNodeWithTag(CARD).getUnclippedBoundsInRoot()
        val name = composeTestRule.onNodeWithText("닭가슴살", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val date = composeTestRule.onNodeWithText(DATE_LINE, useUnmergedTree = true).getUnclippedBoundsInRoot()

        tapAt(60.dp, name.top - card.top + 40.dp)
        composeTestRule.runOnIdle { assertEquals("picture", 1, edits) }
        tapAt(name.left - card.left + 10.dp, name.top - card.top + 5.dp)
        composeTestRule.runOnIdle { assertEquals("name", 2, edits) }
        tapAt(date.left - card.left + 10.dp, date.top - card.top + 5.dp)
        composeTestRule.runOnIdle { assertEquals("date", 3, edits) }
    }

    @Test
    fun a_tap_beside_minus_and_plus_opens_nothing() {
        show()
        val card = composeTestRule.onNodeWithTag(CARD).getUnclippedBoundsInRoot()
        val count = composeTestRule.onNodeWithText("2", useUnmergedTree = true).getUnclippedBoundsInRoot()

        // The number itself, and the empty space left of the minus
        tapAt(count.left - card.left + 2.dp, count.top - card.top + 8.dp)
        tapAt(130.dp, count.top - card.top + 8.dp)

        composeTestRule.runOnIdle { assertEquals(0 to 0, edits to counts) }
    }

    @Test
    fun at130PercentFontSize_the_count_is_whole_and_the_mark_stays_on_one_line() {
        show(fontScale = 1.3f)

        val count = layoutOf("2")
        assertTrue("the count is cut", count.multiParagraph.height <= count.size.height + 1)
        val line = layoutOf(DATE_LINE)
        val mark = DATE_LINE.indexOf("날짜")
        assertEquals("날짜 확인", line.getLineForOffset(mark), line.getLineForOffset(DATE_LINE.lastIndex))
    }

    private fun assertStandInLineIsWhole(fontScale: Float) {
        show(fontScale, standIn, standIn.copy(id = "2", expiryDate = "20991227", needsLabelCheck = true))

        for (text in listOf(STAND_IN_LINE, STAND_IN_LINE.replace("26", "27"))) {
            val line = layoutOf(text)
            val lastLine = line.lineCount - 1
            assertEquals("all of it is shown", text.length, line.getLineEnd(lastLine, visibleEnd = true))
            assertFalse("the end is cut off", line.multiParagraph.height > line.size.height + 1 || line.isLineEllipsized(lastLine))
            assertEquals("포장 확인", line.getLineForOffset(text.indexOf("포장")), lastLine)
        }
    }

    @Test
    fun a_similar_product_s_date_says_so_also_in_place_of_the_label_line() = assertStandInLineIsWhole(1f)

    @Test
    fun at130PercentFontSize_the_similar_product_s_line_is_whole() = assertStandInLineIsWhole(1.3f)

    @Test
    fun at200PercentFontSize_the_similar_product_s_line_is_whole() = assertStandInLineIsWhole(2f)

    @Test
    fun a_missing_date_a_past_date_and_a_date_to_check_come_before_the_similar_product_s_line() {
        show(
            1f,
            standIn.copy(id = "1", needsExpiryInput = true),
            standIn.copy(id = "2", expiryDate = "20261221", arrivalDate = "20261220"),
            standIn.copy(id = "3", expiryDate = "20991228", needsDateCheck = true),
            standIn.copy(id = "4", expiryDate = "20991229", dateStandIn = false)
        )

        composeTestRule.onNodeWithText("소비기한 입력 필요", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText(DATE_LINE, useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("소비기한 2099.12.28 · 날짜\u00A0확인", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("소비기한 2099.12.29", useUnmergedTree = true).assertExists()
        composeTestRule.onAllNodesWithText("비슷한 식품", substring = true, useUnmergedTree = true).assertCountEquals(0)
    }

    private companion object {
        const val STAND_IN_LINE = "비슷한 식품 기준 2099.12.26 · 포장\u00A0확인"
        const val CARD = "card"
        const val DATE_LINE = "소비기한 2026.12.21 · 날짜\u00A0확인"
    }
}
