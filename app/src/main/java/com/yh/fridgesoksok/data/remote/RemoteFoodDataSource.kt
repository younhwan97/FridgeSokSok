package com.yh.fridgesoksok.data.remote

import com.yh.fridgesoksok.data.model.FoodEntity
import com.yh.fridgesoksok.data.model.ReceiptEntity

interface RemoteFoodDataSource {

    suspend fun addFoods(fridgeId: String, foods: List<FoodEntity>): List<FoodEntity>

    suspend fun getFoods(fridgeId: String): List<FoodEntity>

    suspend fun deleteFood(foodId: String): Boolean

    suspend fun updateFood(foodEntity: FoodEntity): FoodEntity

    /** One scan of one to three pictures (JPEG) */
    suspend fun uploadReceiptImages(images: List<ByteArray>): List<ReceiptEntity>

}