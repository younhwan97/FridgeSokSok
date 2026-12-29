package com.yh.fridgesoksok.presentation.edit_food.comp

import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yh.fridgesoksok.presentation.theme.FridgeSokSokTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditFoodTopAppBarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun showTopAppBar(onDeleteClick: (() -> Unit)?) {
        composeTestRule.setContent {
            FridgeSokSokTheme {
                EditFoodTopAppBar(
                    title = "변경하기",
                    isNavigationEnabled = true,
                    onNavigationClick = {},
                    onDeleteClick = onDeleteClick
                )
            }
        }
    }

    @Test
    fun 저장된_식품을_수정할_때는_삭제_버튼을_누를_수_있어야_한다() {
        var clicks = 0
        showTopAppBar(onDeleteClick = { clicks++ })

        composeTestRule.onNodeWithText("삭제").assertTouchHeightIsEqualTo(48.dp).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun 새_식품을_추가할_때는_삭제_버튼이_없어야_한다() {
        showTopAppBar(onDeleteClick = null)

        composeTestRule.onNodeWithText("삭제").assertDoesNotExist()
    }
}
