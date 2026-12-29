package com.yh.fridgesoksok.presentation.recipe_detail

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.common.SessionEvents
import com.yh.fridgesoksok.presentation.SharedViewModel
import com.yh.fridgesoksok.presentation.model.RecipeModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// The report button is the last thing on a recipe, below its steps (or its plain text)
@RunWith(AndroidJUnit4::class)
class RecipeReportButtonTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val repository = ReportOnlyRecipeRepository()

    private fun showRecipeDetail(steps: List<String>) {
        val recipe = RecipeModel(
            id = "recipe-1",
            recipeImageUrl = "",
            recipeName = "김치 돼지고기 볶음",
            recipeContent = "달군 팬에 김치와 돼지고기를 볶아 주세요.",
            ingredients = listOf("김치", "돼지고기"),
            ingredientTypes = listOf(1, 3),
            createdAt = "2026-12-29",
            steps = steps
        )
        val sharedViewModel = SharedViewModel(SessionEvents()).apply { setSelectedRecipe(recipe) }
        val viewModel = recipeDetailViewModel(repository)
        composeTestRule.setContent {
            RecipeDetailScreen(
                navController = rememberNavController(),
                sharedViewModel = sharedViewModel,
                viewModel = viewModel
            )
        }
        // The recipe list comes first; the fridge ingredient chips inside it scroll too
        composeTestRule.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText("레시피 신고"))
    }

    @Test
    fun 누르면_신고하고_버튼이_신고했어요로_바뀌어야_한다() {
        showRecipeDetail(steps = (1..15).map { "$it 번째 단계: 재료를 넣어 중불에서 골고루 볶아 주세요." })

        composeTestRule.onNodeWithText("레시피 신고").assertIsEnabled().assertHeightIsAtLeast(48.dp).performClick()

        composeTestRule.onNodeWithText("신고했어요").assertIsNotEnabled()
        assertEquals(listOf("recipe-1"), repository.reportedIds)
    }

    @Test
    fun 실패하면_알려주고_다시_누를_수_있어야_한다() {
        repository.result = Resource.Error("not found", status = 404)
        showRecipeDetail(steps = emptyList())

        composeTestRule.onNodeWithText("레시피 신고").performClick()

        composeTestRule.onNodeWithText("레시피 신고에 실패했어요.").assertExists()
        composeTestRule.onNodeWithText("레시피 신고").assertIsEnabled()
    }
}
