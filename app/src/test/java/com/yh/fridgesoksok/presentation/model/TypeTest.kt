package com.yh.fridgesoksok.presentation.model

import org.junit.Assert.*
import org.junit.Test

class TypeTest {

    @Test
    fun `서버에 추가된 카테고리 18~22를 인식해야 한다`() {
        assertEquals(Type.Vegetables, Type.fromId(18))
        assertEquals(Type.Fruits, Type.fromId(19))
        assertEquals(Type.Eggs, Type.fromId(20))
        assertEquals(Type.Alcohol, Type.fromId(21))
        assertEquals(Type.BabyFood, Type.fromId(22))
    }

    @Test
    fun `확장 카테고리가 꺼져 있으면 선택지에서 제외해야 한다`() {
        val selectable = Type.selectable(extendedEnabled = false)

        assertTrue(selectable.none { it.isExtended })
        assertTrue(Type.Meat in selectable)
    }

    @Test
    fun `확장 카테고리가 켜지면 모든 카테고리를 선택지에 포함해야 한다`() {
        assertEquals(Type.entries.toList(), Type.selectable(extendedEnabled = true))
    }

    @Test
    fun `카테고리 id는 중복되지 않아야 한다`() {
        assertEquals(Type.entries.size, Type.entries.map { it.id }.toSet().size)
    }

    @Test
    fun `채소와 과일은 확장 카테고리가 꺼져 있어도 선택할 수 있어야 한다`() {
        val selectable = Type.selectable(extendedEnabled = false)

        assertTrue(Type.Vegetables in selectable)
        assertTrue(Type.Fruits in selectable)
        assertFalse(Type.Eggs in selectable)
        assertFalse(Type.Alcohol in selectable)
        assertFalse(Type.BabyFood in selectable)
    }

    @Test
    fun `채소와 과일은 전용 아이콘을 써야 한다`() {
        assertEquals(com.yh.fridgesoksok.R.drawable.vegetables, Type.Vegetables.icon)
        assertEquals(com.yh.fridgesoksok.R.drawable.vegetables_large, Type.Vegetables.iconLarge)
        assertEquals(com.yh.fridgesoksok.R.drawable.fruits, Type.Fruits.icon)
        assertEquals(com.yh.fridgesoksok.R.drawable.fruits_large, Type.Fruits.iconLarge)
    }

    @Test
    fun `서버에 알리는 새 카테고리는 선택지에 있는 것과 같아야 한다`() {
        for (extended in listOf(false, true)) {
            val shownNewer = Type.selectable(extended).map { it.id }.filter { it >= 18 }.sorted()
            assertEquals(shownNewer, com.yh.fridgesoksok.common.NewerCategories.shown(extended))
        }
        assertEquals("18,19", com.yh.fridgesoksok.common.NewerCategories.queryValue(extendedEnabled = false))
    }
}
