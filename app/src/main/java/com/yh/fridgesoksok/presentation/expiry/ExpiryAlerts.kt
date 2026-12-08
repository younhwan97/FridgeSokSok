package com.yh.fridgesoksok.presentation.expiry

import com.yh.fridgesoksok.presentation.model.FoodModel

/**
 * 소비기한 알림함에 보여 줄 식품 묶음 (냉장고 목록에서 바로 계산 → 서버·인터넷 없이도 항상 정확)
 * - expired: 소비기한이 지난 식품 (dDay < 0)
 * - today: 오늘까지인 식품 (dDay == 0)
 * - soon: [SOON_DAYS]일 안에 끝나는 식품 (1..SOON_DAYS)
 */
data class ExpiryAlerts(
    val expired: List<FoodModel> = emptyList(),
    val today: List<FoodModel> = emptyList(),
    val soon: List<FoodModel> = emptyList()
) {
    val count: Int get() = expired.size + today.size + soon.size
    val isEmpty: Boolean get() = count == 0

    companion object {
        const val SOON_DAYS = 3L

        fun from(foods: List<FoodModel>): ExpiryAlerts {
            val sorted = foods.sortedWith(compareBy<FoodModel> { it.dDay }.thenBy { it.itemName })
            return ExpiryAlerts(
                expired = sorted.filter { it.dDay < 0 },
                today = sorted.filter { it.dDay == 0L },
                soon = sorted.filter { it.dDay in 1..SOON_DAYS }
            )
        }
    }
}
