package com.yh.fridgesoksok.data.model

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.local.model.CachedFood
import com.yh.fridgesoksok.local.model.toCached
import com.yh.fridgesoksok.local.model.toEntity
import com.yh.fridgesoksok.presentation.model.toDomain
import com.yh.fridgesoksok.presentation.model.toPresentation
import com.yh.fridgesoksok.remote.model.CommonResponse
import com.yh.fridgesoksok.remote.model.FoodResponse
import com.yh.fridgesoksok.remote.model.toEntity
import com.yh.fridgesoksok.remote.model.toRequest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A food's storage (냉장/냉동/실온) travels server → entity → domain → screen → request and through the offline cache.
 */
class StorageMappingTest {

    private val gson = Gson()

    private fun parseFoods(json: String): List<FoodResponse> =
        gson.fromJson<CommonResponse<List<FoodResponse>>>(
            json, object : TypeToken<CommonResponse<List<FoodResponse>>>() {}.type
        ).data.orEmpty()

    @Test
    fun `the server's storage reaches the screen and goes back unchanged`() {
        val response = parseFoods(
            """{ "message": "Success", "status": 200, "data": [
                 { "id": "a", "itemName": "만두", "registerDate": "2026-12-14", "expiryDate": "2027-06-12",
                   "count": 1, "categoryId": 9, "storage": "냉동" } ] }"""
        ).single()

        val food = response.toEntity().toDomain()
        assertEquals(Storage.FREEZER, food.storage)
        assertEquals(Storage.FREEZER, food.toPresentation().storage)
        assertEquals(Storage.FREEZER, food.toPresentation().toDomain().storage)
        assertEquals("냉동", food.toEntity().toRequest().storage)
    }

    @Test
    fun `a food from a server without storage is in the fridge`() {
        val response = parseFoods(
            """{ "message": "Success", "status": 200, "data": [
                 { "id": "a", "itemName": "우유", "registerDate": "2026-12-14", "expiryDate": "2026-12-20",
                   "count": 1, "categoryId": 6 } ] }"""
        ).single()

        assertEquals(Storage.FRIDGE, response.toEntity().storage)
        assertEquals("냉장", response.toEntity().toRequest().storage)
    }

    @Test
    fun `the offline cache keeps the storage`() {
        val entity = FoodEntity("1", "fridge", "감자", "20261230", 1, 3, "20261214", storage = Storage.PANTRY)

        val json = gson.toJson(entity.toCached())
        val back = gson.fromJson(json, CachedFood::class.java).toEntity()

        assertEquals(entity, back)
    }

    @Test
    fun `a cache file written before storage existed reads as fridge`() {
        val old = """{"id":"1","fridgeId":"fridge","itemName":"우유","expiryDate":"20261220","categoryId":6,"count":1,"createdAt":"20261214"}"""

        assertEquals(Storage.FRIDGE, gson.fromJson(old, CachedFood::class.java).toEntity().storage)
    }

    @Test
    fun `the suggested storage reaches the screen beside the chosen one and goes back unchanged`() {
        val response = parseFoods(
            """{ "message": "Success", "status": 200, "data": [
                 { "id": "a", "itemName": "삼겹살", "registerDate": "2026-12-14", "expiryDate": "2027-04-13",
                   "count": 1, "categoryId": 11, "storage": "냉동", "suggestedStorage": "냉장" } ] }"""
        ).single()

        val food = response.toEntity().toDomain()
        assertEquals(Storage.FREEZER, food.storage)
        assertEquals(Storage.FRIDGE, food.suggestedStorage)
        assertEquals(Storage.FRIDGE, food.toPresentation().suggestedStorage)
        assertEquals(Storage.FRIDGE, food.toPresentation().toDomain().suggestedStorage)
        assertEquals("냉장", food.toEntity().toRequest().suggestedStorage)
        assertEquals(Storage.FRIDGE, food.toEntity().toCached().toEntity().suggestedStorage)
    }

    @Test
    fun `a food without a suggested storage has none and sends none`() {
        val response = parseFoods(
            """{ "message": "Success", "status": 200, "data": [
                 { "id": "a", "itemName": "우유", "registerDate": "2026-12-14", "expiryDate": "2026-12-20",
                   "count": 1, "categoryId": 6, "storage": "냉장" } ] }"""
        ).single()

        assertEquals(null, response.toEntity().suggestedStorage)
        assertEquals(null, response.toEntity().toRequest().suggestedStorage)
        assertEquals(false, gson.toJson(response.toEntity().toRequest()).contains("suggestedStorage"))
        assertEquals(null, gson.fromJson("""{"id":"1","itemName":"감자"}""", CachedFood::class.java).toEntity().suggestedStorage)
    }
}
