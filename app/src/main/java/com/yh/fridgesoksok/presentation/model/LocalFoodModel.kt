package com.yh.fridgesoksok.presentation.model

import com.yh.fridgesoksok.domain.model.LocalFood

data class LocalFoodModel(
    val itemName: String,
    val categoryId: Int,
    val hours: Int,
    // 냉동 보관 시간 (신선식품 표에 있는 이름만)
    val frozenHours: Int? = null,
    // 거의 냉동으로만 파는 종류(만두, 볶음밥, 핫도그 ...)이고 냉동 시간이 있는 이름: 냉동으로 추천한다
    val usuallyFrozen: Boolean = false,
    // 서버가 실온으로 두는 신선식품 (감자, 양파, 바나나 ...): 실온으로 추천한다
    val roomTemperature: Boolean = false
)

fun LocalFood.toPresentation(): LocalFoodModel =
    LocalFoodModel(
        itemName = itemName,
        categoryId = categoryId,
        hours = hours,
        frozenHours = frozenHours,
        usuallyFrozen = usuallyFrozen,
        roomTemperature = roomTemperature
    )