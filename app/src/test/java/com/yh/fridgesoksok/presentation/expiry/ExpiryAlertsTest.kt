package com.yh.fridgesoksok.presentation.expiry

import com.yh.fridgesoksok.presentation.model.FoodModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpiryAlertsTest {

    private fun food(id: String, dDay: Long, name: String = id) = FoodModel(
        id = id, fridgeId = "f", itemName = name, expiryDate = "2026-12-08",
        categoryId = 1, createdAt = "2026-12-01", dDay = dDay
    )

    @Test
    fun `지남 오늘 3일안 으로 나누고 4일 이상은 뺀다`() {
        val alerts = ExpiryAlerts.from(
            listOf(food("a", -2), food("b", 0), food("c", 1), food("d", 3), food("e", 4), food("f", 30))
        )
        assertEquals(listOf("a"), alerts.expired.map { it.id })
        assertEquals(listOf("b"), alerts.today.map { it.id })
        assertEquals(listOf("c", "d"), alerts.soon.map { it.id })
        assertEquals(4, alerts.count)
    }

    @Test
    fun `급한 순서 다음 이름 순으로 정렬`() {
        val alerts = ExpiryAlerts.from(listOf(food("x", 2, "우유"), food("y", 1, "두부"), food("z", 2, "계란")))
        assertEquals(listOf("두부", "계란", "우유"), alerts.soon.map { it.itemName })
    }

    @Test
    fun `빈 목록이면 비어 있음`() {
        val alerts = ExpiryAlerts.from(emptyList())
        assertTrue(alerts.isEmpty)
        assertEquals(0, alerts.count)
    }
}
