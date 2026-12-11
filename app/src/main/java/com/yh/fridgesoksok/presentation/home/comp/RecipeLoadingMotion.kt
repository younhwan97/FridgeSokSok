package com.yh.fridgesoksok.presentation.home.comp

import com.yh.fridgesoksok.R
import kotlin.math.PI
import kotlin.math.sin

/**
 * Timing of the AI recipe loading animation ([HomeGeneratingRecipe]): the 냉장고속속 fridge hops
 * and the app's own food icons pop out of it one after another (속속), rise, drift sideways and
 * fade. Pure functions of the elapsed time so the motion can be unit tested. Distances in dp,
 * angles in degrees.
 */
internal object RecipeLoadingMotion {

    /** Category icons of the app, in the order they pop out. An even count keeps sides alternating across the loop. */
    val FOODS = listOf(
        R.drawable.meat_large,
        R.drawable.ingredients_large,
        R.drawable.seafood_large,
        R.drawable.daily_large,
        R.drawable.kimchi_large,
        R.drawable.tofu_large,
    )

    const val POP_INTERVAL_MS = 450
    const val FLIGHT_MS = 1350
    const val HOP_MS = 220
    const val RISE_DP = 52f
    const val DRIFT_DP = 40f
    const val TILT_DEG = 16f
    const val MIN_SCALE = 0.4f

    private const val GROW_END = 0.35f
    private const val FADE_IN_END = 0.12f
    private const val FADE_OUT_START = 0.65f

    data class FoodFrame(
        val offsetX: Float,
        val offsetY: Float,
        val scale: Float,
        val alpha: Float,
        val rotation: Float
    )

    private val HIDDEN = FoodFrame(offsetX = 0f, offsetY = 0f, scale = MIN_SCALE, alpha = 0f, rotation = 0f)

    fun cycleMs(itemCount: Int): Int = itemCount * POP_INTERVAL_MS

    /** Where food [index] is at [timeMs]; offsets are from its start point inside the fridge (negative y = up). */
    fun food(timeMs: Long, index: Int, itemCount: Int): FoodFrame {
        val local = Math.floorMod(timeMs - index.toLong() * POP_INTERVAL_MS, cycleMs(itemCount).toLong())
        if (local >= FLIGHT_MS) return HIDDEN

        val p = local.toFloat() / FLIGHT_MS
        val side = if (index % 2 == 0) -1f else 1f
        val reach = if ((index / 2) % 2 == 0) 1f else 0.6f
        val alpha = when {
            p < FADE_IN_END -> p / FADE_IN_END
            p <= FADE_OUT_START -> 1f
            else -> (1f - p) / (1f - FADE_OUT_START)
        }
        return FoodFrame(
            offsetX = side * reach * DRIFT_DP * p,
            offsetY = -RISE_DP * easeOut(p),
            scale = MIN_SCALE + (1f - MIN_SCALE) * easeOut(minOf(1f, p / GROW_END)),
            alpha = alpha,
            rotation = side * TILT_DEG * p
        )
    }

    /** How far the fridge is squashed at [timeMs]: 0 at rest, 1 at the bottom of the hop it makes at every pop. */
    fun fridgeHop(timeMs: Long): Float {
        val local = Math.floorMod(timeMs, POP_INTERVAL_MS.toLong())
        return if (local >= HOP_MS) 0f else sin(PI * local / HOP_MS).toFloat()
    }

    private fun easeOut(x: Float): Float {
        val rest = 1f - x
        return 1f - rest * rest * rest
    }
}
