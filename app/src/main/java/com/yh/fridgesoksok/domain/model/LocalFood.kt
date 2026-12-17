package com.yh.fridgesoksok.domain.model

data class LocalFood(
    val itemName: String,
    val categoryId: Int,
    val hours: Int,
    // 냉동 보관 시간 (신선식품 표에 있는 이름만, 나머지는 null)
    val frozenHours: Int? = null,
    // 거의 냉동으로만 파는 종류(만두, 볶음밥, 핫도그 ...)이고 냉동 시간이 있는 이름
    val usuallyFrozen: Boolean = false,
    // 서버가 실온으로 두는 신선식품 (감자, 양파, 바나나 ...)
    val roomTemperature: Boolean = false
)