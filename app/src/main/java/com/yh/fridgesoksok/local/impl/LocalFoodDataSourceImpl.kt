package com.yh.fridgesoksok.local.impl

import com.yh.fridgesoksok.data.local.LocalFoodDataSource
import com.yh.fridgesoksok.data.model.LocalFoodEntity
import com.yh.fridgesoksok.local.freshfood.FreshFoodCatalog
import com.yh.fridgesoksok.local.model.toEntity
import com.yh.fridgesoksok.local.model.toLocal
import com.yh.fridgesoksok.local.room.dao.FoodDao
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

// Same as the LIMIT in FoodDao.searchFoodByKeyword
private const val SEARCH_LIMIT = 20

class LocalFoodDataSourceImpl @Inject constructor(
    private val foodDao: FoodDao,
    private val freshFoods: Lazy<FreshFoodCatalog> = Lazy { FreshFoodCatalog.EMPTY }
) : LocalFoodDataSource {

    override suspend fun insertFoods(foods: List<LocalFoodEntity>): Boolean {
        val result = foodDao.insertAll(foods = foods.map { it.toLocal() })
        return result.size == foods.size
    }

    /**
     * Follows the server's receipt lookup order so a picked suggestion gets the same shelf life as a
     * scanned item: the fresh-food table first (its value wins for a name it has), then the dictionary
     * (product registry) value. Categories are mapped to the ones the app supports, as the server does.
     */
    override suspend fun searchFoods(query: String): List<LocalFoodEntity> {
        val catalog = withContext(Dispatchers.IO) { freshFoods.get() } // reads the asset on first use
        val fresh = catalog.search(query, SEARCH_LIMIT)
        val dictionary = foodDao.searchFoodByKeyword(query).map { row ->
            catalog.match(row.itemName)
                ?: row.toEntity().let { it.copy(categoryId = catalog.categoryIdForApp(it.categoryId)) }
        }
        return (fresh + dictionary).distinct().take(SEARCH_LIMIT)
    }

    override suspend fun getCount(): Int {
        return foodDao.getCount()
    }

    override suspend fun deleteFoods(): Int {
        return foodDao.deleteFoods()
    }
}