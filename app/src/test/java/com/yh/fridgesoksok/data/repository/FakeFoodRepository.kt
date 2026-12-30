package com.yh.fridgesoksok.data.repository

import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.model.Food
import com.yh.fridgesoksok.domain.model.LocalFood
import com.yh.fridgesoksok.domain.model.Receipt
import com.yh.fridgesoksok.domain.repository.FoodRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class FakeFoodRepository : FoodRepository {

    private val foodMap = mutableMapOf<String, MutableList<Food>>()
    private val localFoods = mutableListOf<LocalFood>()
    private val receipts = mutableListOf<Receipt>()

    // true 이면 getFoods/updateFood/deleteFood 가 서버 오류(500)를 반환 (테스트용)
    var shouldFail = false

    // updateFood 에 전달된 값 (서버 전송 횟수/내용 검증용)
    val updatedFoods = mutableListOf<Food>()

    // 마지막으로 업로드된 사진들 (테스트 검증용)
    var lastUploadedImages: List<ByteArray> = emptyList()
        private set

    // 영수증 업로드 횟수 (다시 시도 검증용)
    var receiptUploadCount = 0
        private set

    // null 이 아니면 uploadReceiptImages 가 이 상태값으로 실패 (HTTP 상태 코드 또는 Resource.STATUS_NETWORK_ERROR)
    var receiptUploadError: Int? = null

    fun setReceipts(items: List<Receipt>) {
        receipts.clear()
        receipts.addAll(items)
    }

    fun addedCount(fridgeId: String): Int = foodMap[fridgeId].orEmpty().size

    override fun addFoods(fridgeId: String, foods: List<Food>): Flow<Resource<List<Food>>> {
        val list = foodMap.getOrPut(fridgeId) { mutableListOf() }
        list.addAll(foods)
        return flow { emit(Resource.Success(foods)) }
    }

    override fun getFoods(fridgeId: String): Flow<Resource<List<Food>>> {
        if (shouldFail) return flow { emit(Resource.Error("Server error", null, 500)) }
        val foods = foodMap[fridgeId].orEmpty()
        return flow { emit(Resource.Success(foods)) }
    }

    override fun updateFood(food: Food): Flow<Resource<Food>> {
        updatedFoods += food
        if (shouldFail) return flow { emit(Resource.Error("Server error", null, 500)) }
        for ((_, foods) in foodMap) {
            val index = foods.indexOfFirst { it.id == food.id }
            if (index != -1) {
                foods[index] = food
                return flow { emit(Resource.Success(food)) }
            }
        }
        return flow { emit(Resource.Error("Food not found", null, 404)) }
    }

    override fun deleteFood(foodId: String): Flow<Resource<Boolean>> {
        if (shouldFail) return flow { emit(Resource.Error("Server error", null, 500)) }
        var deleted = false
        for ((_, foods) in foodMap) {
            val removed = foods.removeIf { it.id == foodId }
            if (removed) {
                deleted = true
                break
            }
        }
        return flow { emit(Resource.Success(deleted)) }
    }

    override fun uploadReceiptImages(images: List<ByteArray>): Flow<Resource<List<Receipt>>> {
        lastUploadedImages = images
        receiptUploadCount++
        receiptUploadError?.let { status -> return flow { emit(Resource.Error("Upload failed", null, status)) } }
        return flow { emit(Resource.Success(receipts.toList())) }
    }

    override fun initializeLocalFoods(foods: List<LocalFood>): Flow<Resource<Boolean>> {
        localFoods.clear()
        localFoods.addAll(foods)
        return flow { emit(Resource.Success(true)) }
    }

    override fun getCountLocalFoods(): Flow<Resource<Int>> {
        return flow { emit(Resource.Success(localFoods.size)) }
    }

    override fun deleteLocalFoods(): Flow<Resource<Int>> {
        val count = localFoods.size
        localFoods.clear()
        return flow { emit(Resource.Success(count)) }
    }

    override fun searchLocalFoods(keyword: String): Flow<Resource<List<LocalFood>>> {
        val results = localFoods.filter { it.itemName.contains(keyword, ignoreCase = true) }
        return flow { emit(Resource.Success(results)) }
    }
}
