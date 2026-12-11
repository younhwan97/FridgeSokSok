package com.yh.fridgesoksok.presentation.home.comp

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.common.comp.BlockingLoadingOverlay
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor1
import com.yh.fridgesoksok.presentation.theme.CustomPrimaryContainerColor

// Scene inside the light-blue disc (same disc + app-blue art as the bell and recipe buttons).
private val SCENE_SIZE = 184.dp
private val FRIDGE_OFFSET_Y = 9.dp      // fridge bottom sits 46dp below the disc centre
private val FOOD_SIZE = 40.dp
private val FOOD_START_Y = (-14).dp     // just under the fridge top, so foods emerge from behind it

/**
 * Shown while the AI recipe is generated: the 냉장고속속 fridge (the app icon) hops and the app's
 * own food icons pop out of it one after another. Timing lives in [RecipeLoadingMotion].
 */
@Composable
fun HomeGeneratingRecipe() {
    BlockingLoadingOverlay(
        bgColor = Color.Black.copy(alpha = 0.66f),
        showLoading = false,
        showContent = true
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RecipeLoadingAnimation()

            Text(
                text = stringResource(R.string.recipe_generating),
                style = MaterialTheme.typography.bodyMedium,
                color = CustomGreyColor1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RecipeLoadingAnimation() {
    val foods = RecipeLoadingMotion.FOODS
    val cycleMs = RecipeLoadingMotion.cycleMs(foods.size)
    // Read only inside graphicsLayer blocks, so frames redraw layers without recomposing.
    val time: State<Float> = rememberInfiniteTransition(label = "recipeLoading").animateFloat(
        initialValue = 0f,
        targetValue = cycleMs.toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = cycleMs, easing = LinearEasing)),
        label = "recipeLoadingTime"
    )

    Box(
        modifier = Modifier
            .size(SCENE_SIZE)
            .clip(CircleShape)
            .background(CustomPrimaryContainerColor),
        contentAlignment = Alignment.Center
    ) {
        foods.forEachIndexed { index, food ->
            Image(
                painter = painterResource(food),
                contentDescription = null,
                modifier = Modifier
                    .offset(y = FOOD_START_Y)
                    .size(FOOD_SIZE)
                    .graphicsLayer {
                        val frame = RecipeLoadingMotion.food(time.value.toLong(), index, foods.size)
                        translationX = frame.offsetX.dp.toPx()
                        translationY = frame.offsetY.dp.toPx()
                        scaleX = frame.scale
                        scaleY = frame.scale
                        rotationZ = frame.rotation
                        alpha = frame.alpha
                    }
            )
        }

        // Drawn last so the foods come out from behind it.
        Image(
            painter = painterResource(R.drawable.recipe_loading_fridge),
            contentDescription = null,
            modifier = Modifier
                .offset(y = FRIDGE_OFFSET_Y)
                .graphicsLayer {
                    val hop = RecipeLoadingMotion.fridgeHop(time.value.toLong())
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    scaleX = 1f + 0.05f * hop
                    scaleY = 1f - 0.07f * hop
                }
        )
    }
}
