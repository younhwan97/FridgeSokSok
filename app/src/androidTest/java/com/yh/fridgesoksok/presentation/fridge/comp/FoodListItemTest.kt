package com.yh.fridgesoksok.presentation.fridge.comp

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yh.fridgesoksok.presentation.home.HomeUiMode
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.theme.FridgeSokSokTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A card of the fridge screen: two beside each other on a 360dp phone. */
@RunWith(AndroidJUnit4::class)
class FoodListItemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun show(fontScale: Float) = composeTestRule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            FridgeSokSokTheme {
                FoodListItem(
                    modifier = Modifier.requiredWidth(159.dp),
                    mode = HomeUiMode.DEFAULT,
                    food = FoodModel(
                        id = "1", fridgeId = "", itemName = "서울우유", expiryDate = "20261230", categoryId = 6,
                        createdAt = "20261225"
                    ),
                    isSelected = false, onClick = {}, onClickMinus = {}, onClickPlus = {}
                )
            }
        }
    }

    private fun boundsOf(text: String): DpRect =
        composeTestRule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun assertDateIsOnOneLine() {
        val results = mutableListOf<TextLayoutResult>()
        composeTestRule.onNodeWithText(DATE, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val line = results.single()
        assertEquals(1, line.lineCount)
        assertTrue("the date is cut", line.getLineRight(0) <= line.size.width + 1)
    }

    @Test
    fun the_date_stands_at_the_end_of_its_label_s_line() {
        show(fontScale = 1f)

        assertDateIsOnOneLine()
        assertEquals(boundsOf(LABEL).top, boundsOf(DATE).top)
        // 16dp from the card's edge
        assertEquals(143f, boundsOf(DATE).right.value - boundsOf(LABEL).left.value + 16f, 1f)
    }

    @Test
    fun at130PercentFontSize_the_whole_date_is_on_the_second_line() {
        show(fontScale = 1.3f)

        assertDateIsOnOneLine()
        assertTrue(boundsOf(DATE).top >= boundsOf(LABEL).bottom)
        assertEquals(boundsOf(LABEL).left, boundsOf(DATE).left)
    }

    private companion object {
        const val LABEL = "소비기한"
        const val DATE = "2026.12.30"
    }
}
