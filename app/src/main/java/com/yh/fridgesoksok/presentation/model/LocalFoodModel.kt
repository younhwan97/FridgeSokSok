package com.yh.fridgesoksok.presentation.model

import com.yh.fridgesoksok.domain.model.LocalFood

data class LocalFoodModel(
    val itemName: String,
    val categoryId: Int,
    val hours: Int,
    // 냉동 보관 시간 (신선식품 표에 있는 이름만)
    val frozenHours: Int? = null
)

fun LocalFood.toPresentation(): LocalFoodModel =
    LocalFoodModel(
        itemName = itemName,
        categoryId = categoryId,
        hours = hours,
        frozenHours = frozenHours
    )