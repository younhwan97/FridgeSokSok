package com.yh.fridgesoksok.presentation.recipe_detail

import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yh.fridgesoksok.common.SessionEvents
import com.yh.fridgesoksok.presentation.SharedViewModel
import com.yh.fridgesoksok.presentation.model.RecipeModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Once the picture has scrolled away, a top bar in the background colour keeps the recipe text
// from running under the clock and the back button (designer's brand pass of 12 Dec 2026).
@RunWith(AndroidJUnit4::class)
class RecipeDetailTopBarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // Long enough to scroll on any screen
    private val recipe = RecipeModel(
        id = "recipe-1",
        recipeImageUrl = "",
        recipeName = "김치 돼지고기 볶음",
        recipeContent = "",
        ingredients = listOf("김치", "돼지고기"),
        ingredientTypes = listOf(1, 3),
        createdAt = "2026-12-13",
        description = "냉장고에 남은 김치와 돼지고기로 빠르게 만드는 볶음 요리예요.",
        steps = (1..15).map { "$it 번째 단계: 달군 팬에 기름을 두르고 재료를 넣어 중불에서 골고루 볶아 주세요." }
    )

    private fun showRecipeDetail() {
        val sharedViewModel = SharedViewModel(SessionEvents()).apply { setSelectedRecipe(recipe) }
        val viewModel = recipeDetailViewModel()
        composeTestRule.setContent {
            RecipeDetailScreen(
                navController = rememberNavController(),
                sharedViewModel = sharedViewModel,
                viewModel = viewModel
            )
        }
    }

    @Test
    fun 사진이_보이는_동안에는_상단바가_없어야_한다() {
        showRecipeDetail()

        composeTestRule.onNodeWithTag(RECIPE_TOP_BAR_LINE_TAG).assertDoesNotExist()
    }

    @Test
    fun 사진이_지나가면_상단바가_보여야_한다() {
        showRecipeDetail()

        // The recipe list comes first; the fridge ingredient chips inside it scroll too
        composeTestRule.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(2)

        composeTestRule.onNodeWithTag(RECIPE_TOP_BAR_LINE_TAG).assertExists()
    }
}
