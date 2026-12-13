package com.yh.fridgesoksok.presentation.recipe_detail

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// The top bar must fill in before any recipe text can reach the clock or the back button,
// so it shows as soon as the picture's bottom edge passes the bar's bottom, not only once
// the picture has left the screen.
class RecipeTopBarTest {

    private val barBottomPx = 260

    @Test
    fun `맨 위에서는 상단바가 없어야 한다`() {
        assertFalse(isRecipeTopBarShown(firstVisibleItemIndex = 0, firstItemSizePx = 900, firstItemScrollOffsetPx = 0, topBarBottomPx = barBottomPx))
    }

    @Test
    fun `사진 아래 끝이 상단바보다 아래에 있으면 상단바가 없어야 한다`() {
        assertFalse(isRecipeTopBarShown(firstVisibleItemIndex = 0, firstItemSizePx = 900, firstItemScrollOffsetPx = 640, topBarBottomPx = barBottomPx))
    }

    @Test
    fun `사진이 조금 남아 있어도 아래 끝이 상단바를 지나면 상단바가 보여야 한다`() {
        assertTrue(isRecipeTopBarShown(firstVisibleItemIndex = 0, firstItemSizePx = 900, firstItemScrollOffsetPx = 780, topBarBottomPx = barBottomPx))
    }

    @Test
    fun `사진이 화면을 벗어나면 상단바가 보여야 한다`() {
        assertTrue(isRecipeTopBarShown(firstVisibleItemIndex = 1, firstItemSizePx = 400, firstItemScrollOffsetPx = 0, topBarBottomPx = barBottomPx))
    }
}
