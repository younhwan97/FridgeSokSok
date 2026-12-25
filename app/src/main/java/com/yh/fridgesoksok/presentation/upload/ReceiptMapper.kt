package com.yh.fridgesoksok.presentation.upload

import com.yh.fridgesoksok.domain.model.DateBasis
import com.yh.fridgesoksok.domain.model.Receipt
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import com.yh.fridgesoksok.presentation.common.util.shelfLifeExpiryDate
import com.yh.fridgesoksok.presentation.model.FoodModel
import java.time.LocalDate
import java.util.UUID

/**
 * 영수증 인식 결과를 업로드 화면의 식품 목록으로 변환
 * - 이름조차 읽지 못한 항목은 제외
 * - 유통기한 정보가 없는 항목(미매칭)은 오늘 날짜로 두고 사용자 확인 필요로 표시
 * - 제조일 기준(LABEL) 항목은 구입일로 계산한 날짜가 실제보다 늦을 수 있어 포장 확인 필요로 표시
 * - 보관 장소는 서버가 알려준 보관 방법으로, 없으면 이름에 냉동이 있을 때 냉동, 그 밖에는 냉장
 * - 그 보관 장소가 앱의 추천(suggestedStorage)이다. 소비기한 정보가 없는 항목은 냉장이 기본값일 뿐이라 추천으로 치지 않는다
 * - An order's items count from the day it arrived (receivedOn), or from today when fromArrival is false;
 *   without an arrival day, or with one after today, from today. createdAt stays today: it is saved as the day added
 * - A food that starts in the freezer keeps its chilled time apart (chilledShelfLifeHours): it is for 냉장, not for 실온
 * - dateStandIn: the date is that of a similar product, and the list says so
 * - 냉장/냉동 시간을 함께 들고 있어 사용자가 보관 장소를 바꾸면 날짜를 다시 계산할 수 있음 (withStorage)
 */
internal fun List<Receipt>.toUploadFoods(
    today: LocalDate = LocalDate.now(),
    fromArrival: Boolean = true
): List<FoodModel> =
    filter { it.itemName.isNotBlank() }
        .map { item ->
            val shelfLifeHours = item.shelfLifeHours
            val arrivalDay = item.receivedOn?.takeIf { !it.isAfter(today) }
            val startDay = arrivalDay?.takeIf { fromArrival }
            val expiryDate = if (shelfLifeHours == null) {
                today
            } else {
                shelfLifeExpiryDate(shelfLifeHours, startDay ?: today)
            }

            val namedStorage = item.storage
                ?: if (item.itemName.contains(FROZEN_WORD)) Storage.FREEZER else null
            val storage = namedStorage ?: Storage.FRIDGE
            // 냉동으로 시작하는 항목(서버가 냉동으로 맞췄거나 이름에 냉동)은 shelfLifeHours 가 이미 냉동 시간이고, 냉장 시간은 알 수 없음
            val frozenHours = if (storage == Storage.FREEZER) {
                item.frozenShelfLifeHours ?: shelfLifeHours
            } else {
                item.frozenShelfLifeHours
            }
            val usualHours = if (storage == Storage.FREEZER) null else shelfLifeHours

            FoodModel(
                id = UUID.randomUUID().toString(),
                fridgeId = "",
                itemName = item.itemName,
                count = item.count,
                createdAt = today.format(DateFormatter.yyyyMMdd),
                expiryDate = expiryDate.format(DateFormatter.yyyyMMdd),
                categoryId = item.categoryId,
                needsExpiryInput = shelfLifeHours == null,
                needsLabelCheck = shelfLifeHours != null && item.dateBasis == DateBasis.LABEL,
                dateStandIn = shelfLifeHours != null && item.dateStandIn,
                storage = storage,
                shelfLifeHours = usualHours,
                frozenShelfLifeHours = frozenHours,
                chilledShelfLifeHours = item.chilledShelfLifeHours?.takeIf { storage == Storage.FREEZER },
                suggestedStorage = namedStorage ?: storage.takeIf { shelfLifeHours != null },
                arrivalDate = arrivalDay?.format(DateFormatter.yyyyMMdd),
                startDate = startDay?.format(DateFormatter.yyyyMMdd),
                isDateCounted = shelfLifeHours != null,
            )
        }

private const val FROZEN_WORD = "냉동"
