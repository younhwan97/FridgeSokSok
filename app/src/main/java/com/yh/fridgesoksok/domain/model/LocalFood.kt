package com.yh.fridgesoksok.domain.model

data class LocalFood(
    val itemName: String,
    val categoryId: Int,
    val hours: Int,
    // 냉동 보관 시간 (신선식품 표에 있는 이름만, 나머지는 null)
    val frozenHours: Int? = null
)