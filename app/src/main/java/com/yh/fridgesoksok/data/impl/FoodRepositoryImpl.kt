package com.yh.fridgesoksok.data.impl

import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.common.flowWithResource
import com.yh.fridgesoksok.data.local.LocalFoodCacheDataSource
import com.yh.fridgesoksok.data.local.LocalFoodDataSource
import com.yh.fridgesoksok.data.model.toDomain
import com.yh.fridgesoksok.data.model.toEntity
import com.yh.fridgesoksok.data.remote.RemoteFoodDataSource
import com.yh.fridgesoksok.domain.model.Food
import com.yh.fridgesoksok.domain.model.LocalFood
import com.yh.fridgesoksok.domain.model.Receipt
import com.yh.fridgesoksok.domain.repository.FoodRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class FoodRepositoryImpl @Inject constructor(
    private val remoteFoodDataSource: RemoteFoodDataSource,
    private val localFoodDataSource: LocalFoodDataSource,
    private val foodCache: LocalFoodCacheDataSource = LocalFoodCacheDataSource.None
) : FoodRepository {

    override fun addFoods(fridgeId: String, foods: List<Food>): Flow<Resource<List<Food>>> =
        flowWithResource {
            remoteFoodDataSource.addFoods(fridgeId, foods.map { it.toEntity() }).map { it.toDomain() }
        }

    /**
     * 성공하면 목록을 캐시에 저장하고,
     * 네트워크 오류(STATUS_NETWORK_ERROR)면 마지막으로 저장한 목록을 Error.data 로 함께 돌려준다 (오프라인 표시용)
     */
    override fun getFoods(fridgeId: String): Flow<Resource<List<Food>>> =
        flowWithResource {
            remoteFoodDataSource.getFoods(fridgeId)
                .also { foodCache.save(fridgeId, it) }
                .map { it.toDomain() }
        }.map { result ->
            if (result is Resource.Error && result.status == Resource.STATUS_NETWORK_ERROR) {
                val cached = foodCache.load(fridgeId)?.map { it.toDomain() }
                if (cached != null) {
                    Resource.Error(result.message.orEmpty(), data = cached, status = result.status)
                } else result
            } else result
        }.flowOn(Dispatchers.IO) // 캐시 파일 읽기/쓰기를 메인 스레드에서 하지 않도록

    override fun updateFood(food: Food): Flow<Resource<Food>> =
        flowWithResource {
            remoteFoodDataSource.updateFood(food.toEntity()).toDomain()
        }

    override fun deleteFood(foodId: String): Flow<Resource<Boolean>> =
        flowWithResource {
            remoteFoodDataSource.deleteFood(foodId)
        }

    override fun uploadReceiptImages(images: List<ByteArray>): Flow<Resource<List<Receipt>>> =
        flowWithResource {
            remoteFoodDataSource.uploadReceiptImages(images).map { it.toDomain() }
        }

    override fun initializeLocalFoods(foods: List<LocalFood>): Flow<Resource<Boolean>> =
        flowWithResource {
            localFoodDataSource.insertFoods(foods.map { it.toEntity() })
        }

    override fun getCountLocalFoods(): Flow<Resource<Int>> =
        flowWithResource {
            localFoodDataSource.getCount()
        }

    override fun deleteLocalFoods(): Flow<Resource<Int>> =
        flowWithResource {
            localFoodDataSource.deleteFoods()
        }

    override fun searchLocalFoods(keyword: String): Flow<Resource<List<LocalFood>>> =
        flowWithResource {
            localFoodDataSource.searchFoods(keyword).map { it.toDomain() }
        }
}