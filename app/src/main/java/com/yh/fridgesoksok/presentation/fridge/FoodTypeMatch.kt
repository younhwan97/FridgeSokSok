package com.yh.fridgesoksok.presentation.fridge

import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.Type

/**
 * 냉장고 화면의 유형 필터.
 * 냉동 필터는 냉동실에 보관 중인 식품(보관 장소 냉동)과, 보관 장소가 생기기 전에 유형을 냉동으로 골라 둔 식품을 함께 보여준다.
 */
fun FoodModel.matchesType(type: Type): Boolean = when (type) {
    Type.All -> true
    Type.Frozen -> categoryId == Type.Frozen.id || storage == Storage.FREEZER
    else -> categoryId == type.id
}
