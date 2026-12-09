package com.yh.fridgesoksok.presentation.recipe_detail

import com.yh.fridgesoksok.presentation.recipe_detail.comp.isAddedIngredient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddedIngredientTagTest {

    @Test
    fun `추가 재료에 있는 이름만 추가 표시를 받아야 한다`() {
        val added = listOf("양파", "대파")

        assertTrue(isAddedIngredient("양파", added))
        assertFalse(isAddedIngredient("삼겹살", added))
        assertFalse(isAddedIngredient("양파", emptyList()))
    }

    @Test
    fun `공백 차이는 같은 이름으로 봐야 한다`() {
        assertTrue(isAddedIngredient(" 올리브 오일", listOf("올리브오일")))
        assertTrue(isAddedIngredient("올리브오일", listOf("올리브 오일 ")))
    }

    @Test
    fun `빈 이름이나 일부만 겹치는 이름은 표시하지 않아야 한다`() {
        assertFalse(isAddedIngredient(" ", listOf("", " ")))
        assertFalse(isAddedIngredient("대파 흰 부분", listOf("대파")))
    }
}
