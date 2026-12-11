package com.yh.fridgesoksok.presentation.home.comp

import com.yh.fridgesoksok.presentation.home.comp.RecipeLoadingMotion.FLIGHT_MS
import com.yh.fridgesoksok.presentation.home.comp.RecipeLoadingMotion.HOP_MS
import com.yh.fridgesoksok.presentation.home.comp.RecipeLoadingMotion.POP_INTERVAL_MS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Timing of the AI recipe loading animation: the brand fridge hops and the app's own food
 * icons pop out of it one after another (속속), rise, drift sideways and fade.
 */
class RecipeLoadingMotionTest {

    private val count = RecipeLoadingMotion.FOODS.size

    @Test
    fun `uses six distinct food icons of the app so left and right alternate across the loop`() {
        assertEquals(6, count)
        assertEquals(count, RecipeLoadingMotion.FOODS.toSet().size)
    }

    @Test
    fun `a food starts hidden inside the fridge at its pop time`() {
        val frame = RecipeLoadingMotion.food(timeMs = 2L * POP_INTERVAL_MS, index = 2, itemCount = count)

        assertEquals(0f, frame.alpha, 0.001f)
        assertEquals(0f, frame.offsetX, 0.001f)
        assertEquals(0f, frame.offsetY, 0.001f)
        assertEquals(RecipeLoadingMotion.MIN_SCALE, frame.scale, 0.001f)
    }

    @Test
    fun `half way through its flight a food is fully visible above the fridge`() {
        val frame = RecipeLoadingMotion.food(timeMs = FLIGHT_MS / 2L, index = 0, itemCount = count)

        assertEquals(1f, frame.alpha, 0.001f)
        assertTrue("rises", frame.offsetY < -RecipeLoadingMotion.RISE_DP / 2)
        assertTrue("grows", frame.scale > 0.9f)
    }

    @Test
    fun `a food has faded out when its flight ends and stays hidden until its next turn`() {
        val end = RecipeLoadingMotion.food(timeMs = FLIGHT_MS.toLong(), index = 0, itemCount = count)
        val beforeNextTurn = RecipeLoadingMotion.food(
            timeMs = RecipeLoadingMotion.cycleMs(count) - 1L, index = 0, itemCount = count
        )

        assertEquals(0f, end.alpha, 0.001f)
        assertEquals(0f, beforeNextTurn.alpha, 0.001f)
    }

    @Test
    fun `consecutive foods drift to opposite sides, also across the end of the loop`() {
        val mid = FLIGHT_MS / 2L
        val sides = (0 until count + 1).map { pop ->
            val index = pop % count
            RecipeLoadingMotion.food(timeMs = pop * POP_INTERVAL_MS + mid, index = index, itemCount = count)
                .offsetX
        }

        sides.zipWithNext().forEach { (a, b) ->
            assertTrue("opposite sides: $a then $b", a * b < 0f)
        }
    }

    @Test
    fun `the loop is seamless`() {
        val cycle = RecipeLoadingMotion.cycleMs(count).toLong()
        for (t in listOf(0L, 130L, 777L, 1500L, cycle - 1)) {
            for (i in 0 until count) {
                assertEquals(
                    RecipeLoadingMotion.food(t, i, count),
                    RecipeLoadingMotion.food(t + cycle, i, count)
                )
            }
            assertEquals(RecipeLoadingMotion.fridgeHop(t), RecipeLoadingMotion.fridgeHop(t + cycle), 0.0001f)
        }
    }

    @Test
    fun `the fridge hops once at every pop and rests in between`() {
        assertEquals(0f, RecipeLoadingMotion.fridgeHop(0L), 0.001f)
        assertEquals(1f, RecipeLoadingMotion.fridgeHop(HOP_MS / 2L), 0.001f)
        assertEquals(0f, RecipeLoadingMotion.fridgeHop(HOP_MS.toLong()), 0.001f)
        assertEquals(0f, RecipeLoadingMotion.fridgeHop(POP_INTERVAL_MS - 1L), 0.001f)
        assertEquals(1f, RecipeLoadingMotion.fridgeHop(POP_INTERVAL_MS + HOP_MS / 2L), 0.001f)
    }

    @Test
    fun `at most three foods are in the air at once`() {
        val cycle = RecipeLoadingMotion.cycleMs(count)
        for (t in 0 until cycle step 25) {
            val visible = (0 until count).count {
                RecipeLoadingMotion.food(t.toLong(), it, count).alpha > 0f
            }
            assertTrue("$visible foods visible at $t ms", visible <= 3)
        }
    }
}
