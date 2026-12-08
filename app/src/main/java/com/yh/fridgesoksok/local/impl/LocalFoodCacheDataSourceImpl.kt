package com.yh.fridgesoksok.local.impl

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.yh.fridgesoksok.common.Logger
import com.yh.fridgesoksok.data.local.LocalFoodCacheDataSource
import com.yh.fridgesoksok.data.model.FoodEntity
import com.yh.fridgesoksok.local.model.CachedFood
import com.yh.fridgesoksok.local.model.toCached
import com.yh.fridgesoksok.local.model.toEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/**
 * 앱 내부 저장소(filesDir/food_cache)에 냉장고별 JSON 파일로 보관
 */
class LocalFoodCacheDataSourceImpl internal constructor(
    private val dirProvider: () -> File
) : LocalFoodCacheDataSource {

    @Inject
    constructor(@ApplicationContext context: Context) : this({ File(context.filesDir, DIR_NAME) })

    private val gson = Gson()
    private val listType = object : TypeToken<List<CachedFood>>() {}.type
    private val lock = Any()

    override fun save(fridgeId: String, foods: List<FoodEntity>) {
        if (fridgeId.isBlank()) return
        synchronized(lock) {
            try {
                val dir = dirProvider().apply { mkdirs() }
                // 쓰다가 끊겨도 기존 캐시가 깨지지 않도록 임시 파일에 쓴 뒤 교체
                val tmp = File(dir, "${fileName(fridgeId)}.tmp")
                tmp.writeText(gson.toJson(foods.map { it.toCached() }), Charsets.UTF_8)
                val target = File(dir, fileName(fridgeId))
                if (!tmp.renameTo(target)) {
                    target.delete()
                    tmp.renameTo(target)
                }
            } catch (e: Exception) {
                Logger.e(TAG, "식품 목록 캐시 저장 실패", e)
            }
        }
    }

    override fun load(fridgeId: String): List<FoodEntity>? {
        if (fridgeId.isBlank()) return null
        synchronized(lock) {
            return try {
                val file = File(dirProvider(), fileName(fridgeId))
                if (!file.exists()) return null
                gson.fromJson<List<CachedFood>>(file.readText(Charsets.UTF_8), listType)
                    ?.map { it.toEntity() }
            } catch (e: Exception) {
                Logger.e(TAG, "식품 목록 캐시 읽기 실패", e)
                null
            }
        }
    }

    override fun clear() {
        synchronized(lock) {
            dirProvider().deleteRecursively()
        }
    }

    private fun fileName(fridgeId: String) =
        "fridge_" + fridgeId.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json"

    private companion object {
        const val TAG = "FoodCache"
        const val DIR_NAME = "food_cache"
    }
}
