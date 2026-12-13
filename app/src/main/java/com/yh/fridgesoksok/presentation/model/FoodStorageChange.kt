package com.yh.fridgesoksok.presentation.model

import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import com.yh.fridgesoksok.presentation.common.util.shelfLifeExpiryDate
import java.time.LocalDate

/**
 * 보관 장소를 바꾼다.
 * - 냉동실에 넣거나 꺼낼 때, 바뀐 보관의 시간을 알면(영수증 응답, 신선식품 표) 식품을 넣은 날부터 다시 계산한다.
 *   냉동은 품질 기준이라 날짜가 길어지고, 꺼내면 원래 냉장 날짜로 돌아간다.
 * - 시간을 모르면(포장 식품의 냉동, 이름을 찾지 못한 저장 식품) 날짜는 그대로 두고 사용자가 고친다.
 * - 냉장 ↔ 실온은 값이 하나뿐이라 날짜를 바꾸지 않는다.
 */
fun FoodModel.withStorage(newStorage: Storage): FoodModel {
    if (newStorage == storage) return this
    val crossesFreezer = (newStorage == Storage.FREEZER) != (storage == Storage.FREEZER)
    val hours = if (!crossesFreezer) null else if (newStorage == Storage.FREEZER) frozenShelfLifeHours else shelfLifeHours
    if (hours == null) return copy(storage = newStorage)

    val addedOn = runCatching { LocalDate.parse(createdAt, DateFormatter.yyyyMMdd) }.getOrDefault(LocalDate.now())
    return copy(
        storage = newStorage,
        expiryDate = shelfLifeExpiryDate(hours, addedOn).format(DateFormatter.yyyyMMdd),
        needsExpiryInput = false
    )
}
