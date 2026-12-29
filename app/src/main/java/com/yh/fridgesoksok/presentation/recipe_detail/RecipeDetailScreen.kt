package com.yh.fridgesoksok.presentation.recipe_detail

import com.yh.fridgesoksok.R
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.yh.fridgesoksok.presentation.common.comp.Snackbar
import com.yh.fridgesoksok.presentation.common.util.rememberActionCooldown
import com.yh.fridgesoksok.presentation.recipe_detail.comp.RecipeSectionBand
import com.yh.fridgesoksok.presentation.recipe_detail.comp.RecipeContent
import com.yh.fridgesoksok.presentation.recipe_detail.comp.RecipeHeader
import com.yh.fridgesoksok.presentation.recipe_detail.comp.RecipeImage
import com.yh.fridgesoksok.presentation.recipe_detail.comp.RecipeIngredientList
import com.yh.fridgesoksok.presentation.recipe_detail.comp.RecipeIngredientSection
import com.yh.fridgesoksok.presentation.recipe_detail.comp.RecipeReportButton
import com.yh.fridgesoksok.presentation.recipe_detail.comp.RecipeSteps
import kotlinx.coroutines.flow.collectLatest

/** Test tag of the line under the top bar, present only while the bar is shown. */
internal const val RECIPE_TOP_BAR_LINE_TAG = "recipe_detail_top_bar_line"

private val RecipeTopBarHeight = 60.dp

/**
 * The top bar shows once the picture (the first item) has scrolled up past the bar's bottom edge,
 * so recipe text never reaches the clock or the back button, even while a sliver of the picture is left.
 */
internal fun isRecipeTopBarShown(
    firstVisibleItemIndex: Int,
    firstItemSizePx: Int,
    firstItemScrollOffsetPx: Int,
    topBarBottomPx: Int
): Boolean = firstVisibleItemIndex > 0 || firstItemSizePx - firstItemScrollOffsetPx < topBarBottomPx

@Composable
fun RecipeDetailScreen(
    navController: NavController,
    sharedViewModel: com.yh.fridgesoksok.presentation.SharedViewModel,
    viewModel: RecipeDetailViewModel = hiltViewModel()
) {
    // SharedViewModel에서 선택된 레시피 가져오기
    val recipe by sharedViewModel.selectedRecipe.collectAsStateWithLifecycle()

    // 신고 상태, 실패 시 스낵바 메시징
    val reportState by viewModel.reportState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.errorMessage.collectLatest {
            snackbarHostState.showSnackbar(context.getString(it))
        }
    }

    // 중복처리 제어
    val (canTrigger, triggerCooldown) = rememberActionCooldown()

    // Once the picture has scrolled away, the top bar fills in so text never runs under the clock or the back button
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val topBarBottomPx = WindowInsets.statusBars.getTop(density) + with(density) { RecipeTopBarHeight.roundToPx() }
    val pastImage by remember(topBarBottomPx) {
        derivedStateOf {
            isRecipeTopBarShown(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstItemSizePx = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: Int.MAX_VALUE,
                firstItemScrollOffsetPx = listState.firstVisibleItemScrollOffset,
                topBarBottomPx = topBarBottomPx
            )
        }
    }
    val topBarColor by animateColorAsState(
        targetValue = if (pastImage) MaterialTheme.colorScheme.background else Color.Transparent,
        label = "recipeTopBarColor"
    )

    recipe?.let { currentRecipe ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                item { RecipeImage(currentRecipe.recipeImageUrl, currentRecipe.recipeImageSource) }
                item {
                    RecipeHeader(
                        recipeName = currentRecipe.recipeName,
                        recipeCreatedAt = currentRecipe.createdAt,
                        description = currentRecipe.description,
                        servings = currentRecipe.servings,
                        cookingTime = currentRecipe.cookingTime,
                        difficulty = currentRecipe.difficulty,
                        cookingMethod = currentRecipe.cookingMethod
                    )
                }
                // Sections are separated by one grey band; each section carries its own padding
                item { RecipeSectionBand() }
                item {
                    RecipeIngredientSection(
                        ingredients = currentRecipe.ingredients,
                        ingredientTypes = currentRecipe.ingredientTypes,
                        hasAddedIngredients = currentRecipe.hasAddedIngredients,
                        addedIngredients = currentRecipe.addedIngredients
                    )
                }
                item { RecipeSectionBand() }
                if (currentRecipe.steps.isNotEmpty()) {
                    // Structured recipe: full ingredient list with amounts, then numbered steps
                    if (currentRecipe.ingredientItems.isNotEmpty()) {
                        item {
                            RecipeIngredientList(
                                ingredients = currentRecipe.ingredientItems,
                                servings = currentRecipe.servings,
                                addedIngredients = currentRecipe.addedIngredients
                            )
                        }
                        item { RecipeSectionBand() }
                    }
                    item { RecipeSteps(currentRecipe.steps) }
                } else {
                    // Content that could not be read into steps: show the text as it is
                    item { RecipeContent(currentRecipe.recipeContent) }
                }
                item {
                    RecipeReportButton(
                        state = reportState,
                        onClick = { viewModel.reportRecipe(currentRecipe.id) }
                    )
                }
            }

            // Top bar: above the list, below the back button
            Box(
                modifier = Modifier
                    .zIndex(0.5f)
                    .fillMaxWidth()
                    .background(topBarColor)
                    .statusBarsPadding()
                    .height(RecipeTopBarHeight)
            ) {
                if (pastImage) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag(RECIPE_TOP_BAR_LINE_TAG)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 16.dp)
                    .padding(top = 16.dp)
                    .size(28.dp)
                    .align(Alignment.TopStart)
                    .background(
                        color = Color.Black.copy(alpha = 0.5f),
                        shape = CircleShape
                    )
                    .zIndex(1f),
            ) {
                Icon(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(4.dp)
                        .clickable(enabled = canTrigger) {
                            triggerCooldown()
                            navController.popBackStack()
                        },
                    imageVector = Icons.Default.ArrowBackIosNew,
                    contentDescription = null,
                    tint = Color.White
                )
            }

            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(vertical = 16.dp),
                snackBarHostState = snackbarHostState
            )
        }
    } ?: run {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.error_recipe_load_failed),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}