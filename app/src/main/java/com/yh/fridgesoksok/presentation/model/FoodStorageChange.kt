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
 * - 다시 계산한 날짜가 이미 지난 날이면(몇 주 냉동해 둔 식품을 꺼낼 때: 넣은 날 + 냉장 기간은 과거) 쓰지 않고 날짜를 그대로 둔다.
 *   지난 날짜로 저장되면 기한 지남으로 표시되고, 자동 삭제를 켠 사용자는 식품이 지워진다.
 *   An order's food (arrivalDate) shows the past date instead: the list asks for a look before saving (needsPastDateLook).
 * - A food that started in the freezer and has a chilled time (chilledShelfLifeHours) gets its date in 냉장, also by way
 *   of 실온. 실온 itself never uses that time.
 * - Counts from startDate when the food has one (the day its order arrived), else from the day it was added.
 * - 날짜를 그대로 둔 경우 needsDateCheck 로 표시해 화면이 날짜 확인을 안내한다
 *   (냉동 식품을 냉장으로 옮기면 몇 달짜리 냉동 날짜가 그대로 남기 때문).
 * - 처음 보관 장소(originalStorage: 화면에서 처음 바꾸기 전의 보관, 영수증 항목이면 앱이 추천한 보관)로 돌아오면
 *   그때의 날짜를 되돌리고 날짜 확인 안내도 내린다. 안내는 처음과 다른 보관을 고른 동안에만 보인다.
 */
fun FoodModel.withStorage(newStorage: Storage, today: LocalDate = LocalDate.now()): FoodModel {
    if (newStorage == storage) return this
    val firstStorage = originalStorage ?: storage
    val firstDate = originalExpiryDate ?: expiryDate
    val firstDateCounted = if (originalStorage == null) isDateCounted else isOriginalDateCounted
    if (newStorage == firstStorage) {
        return copy(
            storage = newStorage,
            expiryDate = firstDate,
            needsDateCheck = false,
            originalStorage = null,
            originalExpiryDate = null,
            isDateCounted = firstDateCounted,
            isOriginalDateCounted = false
        )
    }
    val crossesFreezer = (newStorage == Storage.FREEZER) != (storage == Storage.FREEZER)
    val hours = when {
        newStorage == Storage.FRIDGE && chilledShelfLifeHours != null -> chilledShelfLifeHours
        !crossesFreezer -> null
        newStorage == Storage.FREEZER -> frozenShelfLifeHours
        else -> shelfLifeHours
    }
    val moved = copy(
        originalStorage = firstStorage,
        originalExpiryDate = firstDate,
        isOriginalDateCounted = firstDateCounted
    )
    if (hours == null) return moved.copy(storage = newStorage, needsDateCheck = true)

    val startDay = runCatching { LocalDate.parse(startDate ?: createdAt, DateFormatter.yyyyMMdd) }.getOrDefault(today)
    val newDate = shelfLifeExpiryDate(hours, startDay)
    if (arrivalDate == null && newDate.isBefore(today)) return moved.copy(storage = newStorage, needsDateCheck = true)

    return moved.copy(
        storage = newStorage,
        expiryDate = newDate.format(DateFormatter.yyyyMMdd),
        isDateCounted = true,
        needsExpiryInput = false,
        needsDateCheck = false
    )
}
