package com.yh.fridgesoksok.local.model

import com.google.gson.annotations.SerializedName
import com.yh.fridgesoksok.data.model.FoodEntity
import com.yh.fridgesoksok.domain.model.Storage

/**
 * 오프라인 캐시 파일에 저장하는 식품 (JSON 키를 고정해 앱 업데이트·난독화와 무관하게 읽을 수 있게)
 */
data class CachedFood(
    @SerializedName("id") val id: String?,
    @SerializedName("fridgeId") val fridgeId: String?,
    @SerializedName("itemName") val itemName: String?,
    @SerializedName("expiryDate") val expiryDate: String?,
    @SerializedName("categoryId") val categoryId: Int?,
    @SerializedName("count") val count: Int?,
    @SerializedName("createdAt") val createdAt: String?,
    // 보관 장소 (냉장/냉동/실온). 이 필드가 생기기 전의 캐시 파일에는 없음 → 냉장
    @SerializedName("storage") val storage: String? = null,
    @SerializedName("suggestedStorage") val suggestedStorage: String? = null,
)

fun FoodEntity.toCached() = CachedFood(id, fridgeId, itemName, expiryDate, categoryId, count, createdAt, storage.value, suggestedStorage?.value)

fun CachedFood.toEntity() = FoodEntity(
    id = id.orEmpty(),
    fridgeId = fridgeId.orEmpty(),
    itemName = itemName.orEmpty(),
    expiryDate = expiryDate.orEmpty(),
    categoryId = categoryId ?: 0,
    count = count ?: 1,
    createdAt = createdAt.orEmpty(),
    storage = Storage.fromValue(storage),
    suggestedStorage = Storage.fromValueOrNull(suggestedStorage)
)
