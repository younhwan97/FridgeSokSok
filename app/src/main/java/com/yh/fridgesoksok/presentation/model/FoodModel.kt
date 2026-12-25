package com.yh.fridgesoksok.presentation.model

import android.os.Parcelable
import com.yh.fridgesoksok.domain.model.Food
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import kotlinx.parcelize.Parcelize
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Parcelize
data class FoodModel(
    val id: String,
    val fridgeId: String,
    val itemName: String,
    val expiryDate: String,
    val categoryId: Int,
    val count: Int = 1,
    val createdAt: String,
    val dDay: Long = 0,
    // 영수증에서 유통기한을 찾지 못해 사용자가 직접 확인해야 하는 항목 (업로드 화면 전용)
    val needsExpiryInput: Boolean = false,
    // 제조일 기준 소비기한이라 포장에 적힌 날짜 확인이 필요한 항목 (업로드 화면 전용)
    val needsLabelCheck: Boolean = false,
    // The date is that of a similar product; the list says so until the food went through the edit screen (upload list only)
    val dateStandIn: Boolean = false,
    // 보관 장소 (냉장/냉동/실온)
    val storage: Storage = Storage.FRIDGE,
    // 냉동이 아닌 평소 보관(냉장 또는 실온) 시간. 영수증·추천 목록·이름 조회로 알게 된 경우만 (보관 장소를 바꿀 때 날짜 계산용)
    val shelfLifeHours: Int? = null,
    // 냉동 보관 시간. 신선식품만 (보관 장소를 바꿀 때 날짜 계산용)
    val frozenShelfLifeHours: Int? = null,
    // The time in the fridge (냉장 only, never 실온) of a food that started in the freezer, when the receipt answer has one
    val chilledShelfLifeHours: Int? = null,
    // 보관 장소를 바꿨지만 새 보관의 시간을 몰라 날짜를 그대로 둔 식품 → 사용자에게 날짜 확인을 안내 (화면 전용, 저장되지 않음)
    val needsDateCheck: Boolean = false,
    // The storage the app suggested for this food (receipt, or a name that says 냉동); shown beside the chosen one and saved with the food
    val suggestedStorage: Storage? = null,
    // The storage and date the food had before its storage was first changed on this screen (null: not changed).
    // Going back to that storage puts the date back and drops the date check (screen only, never saved)
    val originalStorage: Storage? = null,
    val originalExpiryDate: String? = null,
    // The day the order arrived (yyyyMMdd), for a food read from an order screen that names one (screen only, never saved)
    val arrivalDate: String? = null,
    // The day the shelf life is counted from when it is not the day the food was added (screen only, never saved)
    val startDate: String? = null,
    // Whether expiryDate / originalExpiryDate were counted by the app. A date the user set, or the placeholder of an
    // item without a shelf life, is not, and never moves with the choice of the start day (screen only, never saved)
    val isDateCounted: Boolean = false,
    val isOriginalDateCounted: Boolean = false,
    // The date the food had when it last left the edit screen: the user has looked at it (screen only, never saved)
    val seenDate: String? = null
) : Parcelable

fun Food.toPresentation(): FoodModel {
    val expiry = try {
        LocalDate.parse(expiryDate, DateFormatter.yyyyMMdd)
    } catch (e: Exception) {
        LocalDate.now()
    }
    // 실제 날짜 차이 (개월×30 으로 계산하면 31일/28일 달에서 하루씩 틀림)
    val totalDays = ChronoUnit.DAYS.between(LocalDate.now(), expiry)

    return FoodModel(id, fridgeId, itemName, expiryDate, categoryId, count, createdAt, totalDays, storage = storage, suggestedStorage = suggestedStorage)
}


fun FoodModel.toDomain() =
    Food(id, fridgeId, itemName, expiryDate, categoryId, count, createdAt, storage, suggestedStorage)
