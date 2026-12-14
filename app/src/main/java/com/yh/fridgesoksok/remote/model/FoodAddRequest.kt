package com.yh.fridgesoksok.remote.model

import com.yh.fridgesoksok.data.model.FoodEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class FoodAddRequest(
    val itemName: String,
    val expiryDate: String,
    val categoryId: Int,
    val count: Int,
    // 보관 장소 (냉장/냉동/실온)
    val storage: String? = null,
    // The storage the app suggested before the user chose one (left out when there was none)
    val suggestedStorage: String? = null
)

fun FoodEntity.toRequest(): FoodAddRequest {
    val domainFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
    val serverFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    return FoodAddRequest(
        itemName = itemName,
        categoryId = categoryId,
        count = count,
        expiryDate = LocalDate.parse(expiryDate, domainFormatter).format(serverFormatter),
        storage = storage.value,
        suggestedStorage = suggestedStorage?.value,
    )
}