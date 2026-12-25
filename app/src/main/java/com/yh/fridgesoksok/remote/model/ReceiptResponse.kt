package com.yh.fridgesoksok.remote.model

import com.google.gson.annotations.SerializedName
import com.yh.fridgesoksok.data.model.ReceiptEntity

/**
 * 영수증 인식 결과 항목
 * - 매칭된 항목: 유통기한 DB 정보 포함 (신선식품은 id 가 음수)
 * - 미매칭 항목: {"name","count"} 만 내려옴 → itemName 으로 읽고 shelfLifeHours 는 null
 */
data class ReceiptResponse(
    val id: Long?,
    @SerializedName(value = "itemName", alternate = ["name"])
    val itemName: String?,
    val expirationDescription: String?,
    val foodType: String?,
    val shelfLifeHours: Int?,
    val categoryId: Int?,
    val count: Int?,
    val dateBasis: String?,
    // shelfLifeHours 가 전제하는 보관 방법 (냉장/냉동/실온, 적혀 있지 않으면 null)
    val storage: String? = null,
    // 신선식품의 냉동 보관 시간 (냉동실로 옮길 때 사용)
    val frozenShelfLifeHours: Int? = null,
    // The day the order arrived (yyyy-MM-dd). Only for order screens; paper receipts have none
    val receivedOn: String? = null,
    // The date is that of a similar product, because the food itself was not found
    val dateStandIn: Boolean? = null,
    // The time in the fridge of a food whose shelfLifeHours is its freezer time
    val chilledShelfLifeHours: Int? = null
)

fun ReceiptResponse.toEntity(): ReceiptEntity {
    return ReceiptEntity(
        id = id,
        itemName = itemName.orEmpty(),
        expirationDescription = expirationDescription.orEmpty(),
        foodType = foodType.orEmpty(),
        shelfLifeHours = shelfLifeHours,
        categoryId = categoryId ?: 1,
        count = count ?: 1,
        dateBasis = dateBasis,
        storage = storage,
        frozenShelfLifeHours = frozenShelfLifeHours,
        receivedOn = receivedOn,
        dateStandIn = dateStandIn == true,
        chilledShelfLifeHours = chilledShelfLifeHours
    )
}
