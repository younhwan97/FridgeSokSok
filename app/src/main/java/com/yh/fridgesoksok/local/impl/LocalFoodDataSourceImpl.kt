package com.yh.fridgesoksok.local.impl

import com.yh.fridgesoksok.data.local.LocalFoodDataSource
import com.yh.fridgesoksok.data.model.LocalFoodEntity
import com.yh.fridgesoksok.local.freshfood.FreshFoodCatalog
import com.yh.fridgesoksok.local.freshfood.FrozenFoodTimes
import com.yh.fridgesoksok.local.model.toEntity
import com.yh.fridgesoksok.local.model.toLocal
import com.yh.fridgesoksok.local.room.dao.FoodDao
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

// Same as the LIMIT in FoodDao.searchFoodByKeyword
private const val SEARCH_LIMIT = 20
private const val FROZEN_WORD = "냉동"

class LocalFoodDataSourceImpl @Inject constructor(
    private val foodDao: FoodDao,
    private val freshFoods: Lazy<FreshFoodCatalog> = Lazy { FreshFoodCatalog.EMPTY },
    private val frozenTimes: Lazy<FrozenFoodTimes> = Lazy { FrozenFoodTimes.EMPTY }
) : LocalFoodDataSource {

    override suspend fun insertFoods(foods: List<LocalFoodEntity>): Boolean {
        val result = foodDao.insertAll(foods = foods.map { it.toLocal() })
        return result.size == foods.size
    }

    /**
     * Follows the server's receipt lookup order so a picked suggestion gets the same shelf life as a
     * scanned item: the fresh-food table first (its value wins for a name it has), then the dictionary
     * (product registry) value. Categories are mapped to the ones the app supports, as the server does.
     * A dictionary name with a freezer time carries it, so the storage switch can move its date; a kind
     * nearly always sold frozen (FrozenFoodTimes.isUsuallyFrozen) is marked so the screen suggests 냉동.
     * A name that says 냉동 is left as it is: its one value already is the freezer time.
     */
    override suspend fun searchFoods(query: String): List<LocalFoodEntity> {
        // Both read their assets on first use
        val (catalog, frozen) = withContext(Dispatchers.IO) { freshFoods.get() to frozenTimes.get() }
        val fresh = catalog.search(query, SEARCH_LIMIT)
        val dictionary = foodDao.searchFoodByKeyword(query).map { row ->
            catalog.match(row.itemName)
                ?: row.toEntity().let {
                    // Only a time longer than (or, for a food only sold frozen, equal to) the usual one is a freezer time
                    val frozenHours = frozen.frozenHours(it.itemName)
                        ?.takeIf { hours -> !it.itemName.contains(FROZEN_WORD) && hours >= it.hours }
                    it.copy(
                        categoryId = catalog.categoryIdForApp(it.categoryId),
                        frozenHours = frozenHours,
                        usuallyFrozen = frozenHours != null && frozen.isUsuallyFrozen(it.itemName)
                    )
                }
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