package com.yh.fridgesoksok.presentation.edit_food.comp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.theme.FridgeSokSokTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// On a short phone (360x640 dp, or a larger display size) the 1.11 추천 보관 line pushed the 수량 stepper
// under the bottom button, where it could not be tapped (designer's review of 15 Dec 2026). The form scrolls.
@RunWith(AndroidJUnit4::class)
class EditFoodContentScrollTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // Every optional line shown: the suggestion under the switch and the date notice
    private val food = FoodModel(
        id = "food-1",
        itemName = "김치만두",
        count = 1,
        expiryDate = "20261220",
        categoryId = 7,
        fridgeId = "fridge-1",
        createdAt = "20261215",
        storage = Storage.FRIDGE,
        suggestedStorage = Storage.FREEZER,
        needsDateCheck = true
    )

    @Test
    fun 화면이_짧아도_수량까지_스크롤해서_볼_수_있어야_한다() {
        composeTestRule.setContent {
            FridgeSokSokTheme {
                // Far shorter than the form, as when the bottom button covers its lower half
                Box(Modifier.size(width = 360.dp, height = 240.dp)) {
                    EditFoodContent(
                        food = food,
                        nameError = false,
                        onFoodChange = {},
                        onNameChange = {},
                        onStorageChange = {},
                        onDateEditRequest = {},
                        onSuggestionUpdate = {},
                        onSuggestionClear = {},
                        onSuggestionAnchorPositioned = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("수량").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("날짜를 확인해 주세요.", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun a_past_date_after_a_storage_change_asks_for_a_look_without_saying_it_stayed() {
        composeTestRule.setContent {
            FridgeSokSokTheme {
                EditFoodContent(
                    food = food.copy(
                        expiryDate = "20201220", needsDateCheck = false, isDateCounted = true,
                        arrivalDate = "20201219", startDate = "20201219",
                        originalStorage = Storage.FREEZER, originalExpiryDate = "20210619"
                    ),
                    nameError = false,
                    onFoodChange = {}, onNameChange = {}, onStorageChange = {}, onDateEditRequest = {},
                    onSuggestionUpdate = {}, onSuggestionClear = {}, onSuggestionAnchorPositioned = {}
                )
            }
        }

        composeTestRule.onNodeWithText("날짜를 확인해 주세요.").performScrollTo().assertIsDisplayed()
    }
}
