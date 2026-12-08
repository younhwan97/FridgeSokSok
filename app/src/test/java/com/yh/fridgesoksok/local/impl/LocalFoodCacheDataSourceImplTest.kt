package com.yh.fridgesoksok.local.impl

import com.yh.fridgesoksok.data.model.FoodEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LocalFoodCacheDataSourceImplTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val dir by lazy { File(tmp.root, "food_cache") }
    private val cache by lazy { LocalFoodCacheDataSourceImpl { dir } }

    private val foods = listOf(
        FoodEntity("1", "fridge/1", "우유", "2026-12-10", 3, 2, "2026-12-01"),
        FoodEntity("2", "fridge/1", "계란", "2026-12-20", 20, 10, "2026-12-01"),
    )

    @Test
    fun `저장한 목록을 그대로 다시 읽는다`() {
        cache.save("fridge/1", foods)
        assertEquals(foods, cache.load("fridge/1"))
    }

    @Test
    fun `냉장고별로 따로 저장된다`() {
        cache.save("fridge/1", foods)
        assertNull(cache.load("fridge-2"))
    }

    @Test
    fun `덮어쓰면 마지막 목록`() {
        cache.save("fridge/1", foods)
        cache.save("fridge/1", foods.take(1))
        assertEquals(foods.take(1), cache.load("fridge/1"))
    }

    @Test
    fun `clear 하면 모두 사라진다`() {
        cache.save("fridge/1", foods)
        cache.clear()
        assertNull(cache.load("fridge/1"))
    }

    @Test
    fun `깨진 파일은 null`() {
        cache.save("fridge/1", foods)
        dir.listFiles()!!.first().writeText("{not json")
        assertNull(cache.load("fridge/1"))
    }

    @Test
    fun `빈 냉장고 id 는 저장하지 않는다`() {
        cache.save("", foods)
        assertNull(cache.load(""))
    }
}
