package com.yh.fridgesoksok.data.model

import com.yh.fridgesoksok.domain.model.Food
import com.yh.fridgesoksok.domain.model.Storage

data class FoodEntity(
    val id: String,
    val fridgeId: String,
    val itemName: String,
    val expiryDate: String,
    val categoryId: Int,
    val count: Int,
    val createdAt: String,
    val storage: Storage = Storage.FRIDGE,
    val suggestedStorage: Storage? = null,
)

fun FoodEntity.toDomain(): Food {
    return Food(
        id = id,
        fridgeId = fridgeId,
        itemName = itemName,
        expiryDate = expiryDate,
        categoryId = categoryId,
        count = count,
        createdAt = createdAt,
        storage = storage,
        suggestedStorage = suggestedStorage
    )
}

fun Food.toEntity(): FoodEntity {
    return FoodEntity(
        id = this.id,
        fridgeId = this.fridgeId,
        itemName = this.itemName,
        expiryDate = this.expiryDate,
        categoryId = this.categoryId,
        count = this.count,
        createdAt = this.createdAt,
        storage = this.storage,
        suggestedStorage = this.suggestedStorage
    )
}