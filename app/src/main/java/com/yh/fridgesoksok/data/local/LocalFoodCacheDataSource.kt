package com.yh.fridgesoksok.data.local

import com.yh.fridgesoksok.data.model.FoodEntity

/**
 * 마지막으로 서버에서 받은 냉장고 식품 목록 (인터넷이 없을 때 보여주기 위한 캐시)
 */
interface LocalFoodCacheDataSource {
    /** 실패해도 예외를 던지지 않는다 (캐시는 부가 기능) */
    fun save(fridgeId: String, foods: List<FoodEntity>)

    /** 없거나 읽을 수 없으면 null */
    fun load(fridgeId: String): List<FoodEntity>?

    /** 로그아웃·탈퇴 시 삭제 */
    fun clear()

    /** 캐시를 쓰지 않을 때 (테스트 등) */
    object None : LocalFoodCacheDataSource {
        override fun save(fridgeId: String, foods: List<FoodEntity>) = Unit
        override fun load(fridgeId: String): List<FoodEntity>? = null
        override fun clear() = Unit
    }
}
