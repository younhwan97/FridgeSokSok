package com.yh.fridgesoksok.domain.model

/**
 * 식품 보관 장소. value 는 서버가 쓰는 말 그대로 (영수증 응답의 storage, /api/foods 의 storage)
 */
enum class Storage(val value: String) {
    FRIDGE("냉장"),
    FREEZER("냉동"),
    PANTRY("실온");

    companion object {
        /** 서버 값 → 보관 장소. 값이 없거나 모르는 값이면 null (영수증에서 보관 방법이 적혀 있지 않은 항목) */
        fun fromValueOrNull(value: String?): Storage? = entries.firstOrNull { it.value == value?.trim() }

        /** 서버 값 → 보관 장소. 값이 없으면 냉장 (보관 장소가 생기기 전에 저장된 식품, 1.9.1 이하 앱이 저장한 식품) */
        fun fromValue(value: String?): Storage = fromValueOrNull(value) ?: FRIDGE
    }
}
