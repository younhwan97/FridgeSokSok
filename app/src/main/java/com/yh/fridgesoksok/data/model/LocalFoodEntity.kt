package com.yh.fridgesoksok.data.model

import com.yh.fridgesoksok.domain.model.LocalFood

data class LocalFoodEntity(
    val itemName: String,
    val categoryId: Int,
    val hours: Int,
    val frozenHours: Int? = null,
    val usuallyFrozen: Boolean = false,
    val roomTemperature: Boolean = false
)

fun LocalFood.toEntity(): LocalFoodEntity =
    LocalFoodEntity(
        itemName = itemName,
        categoryId = categoryId,
        hours = hours,
        frozenHours = frozenHours,
        usuallyFrozen = usuallyFrozen,
        roomTemperature = roomTemperature
    )

fun LocalFoodEntity.toDomain(): LocalFood =
    LocalFood(
        itemName = itemName,
        categoryId = categoryId,
        hours = hours,
        frozenHours = frozenHours,
        usuallyFrozen = usuallyFrozen,
        roomTemperature = roomTemperature
    )