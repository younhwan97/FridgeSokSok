package com.yh.fridgesoksok.local.impl

import com.yh.fridgesoksok.data.model.LocalFoodEntity
import com.yh.fridgesoksok.local.freshfood.FreshFoodCatalog
import com.yh.fridgesoksok.local.freshfood.FrozenFoodTimes
import com.yh.fridgesoksok.local.model.FoodLocal
import com.yh.fridgesoksok.local.room.dao.FoodDao
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalFoodDataSourceImplTest {

    /** Returns the given rows for any query, like the Room name list would for a matching prefix. */
    private class FakeFoodDao(private val rows: List<FoodLocal>) : FoodDao {
        override suspend fun insertAll(foods: List<FoodLocal>): List<Long> = foods.map { 0L }
        override suspend fun searchFoodByKeyword(query: String): List<FoodLocal> = rows
        override suspend fun getCount(): Int = rows.size
        override suspend fun deleteFoods(): Int = rows.size
    }

    private val catalog = FreshFoodCatalog.parse(
        """
        item_name	category_id	shelf_life_hours	frozen_shelf_life_hours	storage
        삼겹살	11	72	2880	냉장
        새우	15	24	4320	냉장
        두부	17	168	3600	냉장
        양파	18	720	8640	실온
        """.trimIndent(),
        extendedCategories = false
    )

    private fun search(query: String, vararg rows: FoodLocal): List<LocalFoodEntity> = runBlocking {
        LocalFoodDataSourceImpl(FakeFoodDao(rows.toList()), { catalog }, { frozenTimes }).searchFoods(query)
    }

    private val frozenTimes = FrozenFoodTimes.parse(
        "김치만두\t6480\t1\n치즈떡\t8640\n비비고왕교자\t6480\t1\n삼겹살\t9999\n냉동김치만두\t6480\t1\n이상한만두\t24\t1\n",
        "ending\texcept\n만두\t찐만두|손만두\n교자\t\n"
    )

    @Test
    fun `a dictionary name with a freezer time carries it, and a kind sold frozen is marked`() {
        val result = search("김치", row("김치만두", 7, 120), row("치즈떡", 3, 24))

        assertEquals(
            listOf(
                LocalFoodEntity("김치만두", 7, 120, frozenHours = 6480, usuallyFrozen = true),
                LocalFoodEntity("치즈떡", 3, 24, frozenHours = 8640, usuallyFrozen = false)
            ),
            result
        )
    }

    @Test
    fun `a fresh food kept at room temperature is marked, also for a dictionary row of that food`() {
        assertEquals(
            listOf(
                LocalFoodEntity("양파", 18, 720, frozenHours = 8640, roomTemperature = true),
                LocalFoodEntity("양파 1kg", 18, 720, frozenHours = 8640, roomTemperature = true),
                LocalFoodEntity("양파링", 16, 4320)
            ),
            search("양파", row("양파 1kg", 16, 100), row("양파링", 16, 4320))
        )
    }

    @Test
    fun `a name only registered frozen is marked with the same time as its freezer time`() {
        assertEquals(
            listOf(LocalFoodEntity("비비고 왕교자", 7, 6480, frozenHours = 6480, usuallyFrozen = true)),
            search("비비고", row("비비고 왕교자", 7, 6480))
        )
    }

    @Test
    fun `freezer times do not touch fresh foods, names with 냉동 or a shorter value`() {
        val result = search("x", row("삼겹살", 7, 8640), row("냉동 김치만두", 7, 6480), row("이상한 만두", 7, 120))

        assertEquals(
            listOf(
                LocalFoodEntity("삼겹살", 11, 72, 2880),
                LocalFoodEntity("냉동 김치만두", 7, 6480),
                LocalFoodEntity("이상한 만두", 7, 120)
            ),
            result
        )
    }

    private fun row(name: String, categoryId: Int, hours: Int) = FoodLocal(0, name, categoryId, hours)

    @Test
    fun `a fresh food gets the fresh-food table value, as on a receipt`() {
        val result = search("삼겹", row("삼겹살", 7, 8640))

        assertEquals(listOf(LocalFoodEntity("삼겹살", 11, 72, 2880)), result)
    }

    @Test
    fun `fresh foods are suggested even when the dictionary lacks them`() {
        assertEquals(listOf(LocalFoodEntity("두부", 17, 168, 3600)), search("두부"))
    }

    @Test
    fun `products not in the table keep the dictionary value and come after fresh foods`() {
        val result = search("삼겹", row("삼겹살 양념구이", 14, 4320), row("삼겹살", 7, 8640))

        assertEquals(
            listOf(LocalFoodEntity("삼겹살", 11, 72, 2880), LocalFoodEntity("삼겹살 양념구이", 14, 4320)),
            result
        )
    }

    @Test
    fun `a dictionary name with 냉동 gets the fresh food's freezer time`() {
        assertEquals(listOf(LocalFoodEntity("냉동새우", 15, 4320, 4320)), search("냉동", row("냉동새우", 7, 8640)))
    }

    @Test
    fun `dictionary categories 18 to 22 become their older category, as on the server`() {
        assertEquals(listOf(LocalFoodEntity("막걸리", 2, 240)), search("막걸", row("막걸리", 21, 240)))
    }

    @Test
    fun `at most 20 suggestions`() {
        val rows = (1..30).map { row("삼겹살 양념 $it", 14, 4320) }.toTypedArray()

        val result = search("삼겹", *rows)

        assertEquals(20, result.size)
        assertEquals(LocalFoodEntity("삼겹살", 11, 72, 2880), result.first())
    }
}
