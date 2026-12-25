package com.yh.fridgesoksok.remote.model

import org.junit.Assert.assertFalse
import com.yh.fridgesoksok.presentation.upload.toUploadFoods
import java.time.LocalDate
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.yh.fridgesoksok.data.model.toDomain
import com.yh.fridgesoksok.domain.model.DateBasis
import com.yh.fridgesoksok.domain.model.Storage
import org.junit.Assert.*
import org.junit.Test

/**
 * 서버 변경 문서(receipts/upload 응답 예시) 기준 파싱 검증
 */
class ReceiptResponseTest {

    private val gson = Gson()
    private val type = object : TypeToken<CommonResponse<List<ReceiptResponse>>>() {}.type

    private val body = """
        {
          "message": "Success",
          "status": 200,
          "data": [
            { "id": -168, "itemName": "삼겹살", "expirationDescription": "냉장 3~5일", "foodType": "육류",
              "shelfLifeHours": 72, "categoryId": 11, "count": 1, "storage": "냉장", "dateBasis": "SAFETY",
              "frozenShelfLifeHours": 2880, "frozenDescription": "냉동 4~12개월" },
            { "id": 983327, "itemName": "서울우유", "expirationDescription": "제조일로부터 140일", "foodType": "우유",
              "shelfLifeHours": 3360, "categoryId": 6, "count": 2, "storage": null, "dateBasis": "LABEL",
              "frozenShelfLifeHours": null, "frozenDescription": null },
            { "name": "삼다수", "count": 2 }
          ]
        }
    """.trimIndent()

    private fun parse(json: String = body): List<ReceiptResponse> =
        gson.fromJson<CommonResponse<List<ReceiptResponse>>>(json, type).data.orEmpty()

    @Test
    fun `신선식품의 음수 id를 그대로 읽어야 한다`() {
        val items = parse()

        assertEquals(-168L, items[0].id)
        assertEquals(-168L, items[0].toEntity().id)
    }

    @Test
    fun `새로 추가된 필드가 있어도 기존 필드를 정상적으로 읽어야 한다`() {
        val milk = parse()[1].toEntity()

        assertEquals("서울우유", milk.itemName)
        assertEquals(3360, milk.shelfLifeHours)
        assertEquals(6, milk.categoryId)
        assertEquals(2, milk.count)
    }

    @Test
    fun `미매칭 항목은 name을 이름으로 읽고 유통기한은 null이어야 한다`() {
        val water = parse()[2].toEntity()

        assertEquals("삼다수", water.itemName)
        assertEquals(2, water.count)
        assertNull(water.id)
        assertNull(water.shelfLifeHours)
    }

    @Test
    fun `Int 범위를 넘는 id도 파싱에 실패하지 않아야 한다`() {
        val json = """{"message":"Success","status":200,"data":[{"id":19790421001234,"itemName":"테스트","shelfLifeHours":24,"categoryId":1,"count":1}]}"""

        val item = parse(json).single()

        assertEquals(19790421001234L, item.id)
    }

    @Test
    fun `dateBasis를 도메인 enum으로 변환해야 한다`() {
        val items = parse().map { it.toEntity().toDomain() }

        assertEquals(DateBasis.SAFETY, items[0].dateBasis)
        assertEquals(DateBasis.LABEL, items[1].dateBasis)
        assertNull(items[2].dateBasis)
    }

    @Test
    fun `알 수 없는 dateBasis 값은 null로 처리해야 한다`() {
        assertNull(DateBasis.fromValue("UNKNOWN"))
        assertNull(DateBasis.fromValue(null))
    }

    @Test
    fun `storage and freezer time reach the domain`() {
        val receipts = parse().map { it.toEntity().toDomain() }

        assertEquals(Storage.FRIDGE, receipts[0].storage)
        assertEquals(2880, receipts[0].frozenShelfLifeHours)
        assertNull(receipts[1].storage)
        assertNull(receipts[1].frozenShelfLifeHours)
        assertNull(receipts[2].storage)
    }

    @Test
    fun `실온 and 냉동 are read as their storage`() {
        val json = body.replace("\"storage\": \"냉장\"", "\"storage\": \"실온\"")
            .replace("\"storage\": null", "\"storage\": \"냉동\"")
        val receipts = parse(json).map { it.toEntity().toDomain() }

        assertEquals(Storage.PANTRY, receipts[0].storage)
        assertEquals(Storage.FREEZER, receipts[1].storage)
    }

    @Test
    fun `the arrival day of an order reaches the domain`() {
        val json = body.replaceFirst("\"id\": -168,", "\"id\": -168, \"receivedOn\": \"2026-12-20\",")
            .replaceFirst("\"id\": 983327,", "\"id\": 983327, \"receivedOn\": \"어제\",")
        val receipts = parse(json).map { it.toEntity().toDomain() }

        assertEquals(LocalDate.of(2026, 12, 20), receipts[0].receivedOn)
        assertNull("a day that cannot be read is no day", receipts[1].receivedOn)
        assertNull(receipts[2].receivedOn)
        assertTrue(parse().all { it.toEntity().toDomain().receivedOn == null })
    }

    @Test
    fun `an arrival day the app cannot read leaves a food without one`() {
        for (day in listOf("", "어제", "20261220", "2026-12-20T09:00", "2026-02-30", "12/20")) {
            val receipts = parse(body.replaceFirst("\"id\": -168,", "\"id\": -168, \"receivedOn\": \"$day\","))
                .map { it.toEntity().toDomain() }

            val food = receipts.toUploadFoods(LocalDate.of(2026, 12, 25)).first()

            assertNull(day, receipts.first().receivedOn)
            assertNull(day, food.arrivalDate)
            assertNull(day, food.startDate)
            assertEquals("counted from today, as on a paper receipt", "20261228", food.expiryDate)
        }
    }

    @Test
    fun `whether the date is a similar product's reaches the domain, and missing or null counts as no`() {
        val json = body.replaceFirst("\"id\": -168,", "\"id\": -168, \"dateStandIn\": true,")
            .replaceFirst("\"id\": 983327,", "\"id\": 983327, \"dateStandIn\": false,")
        val receipts = parse(json).map { it.toEntity().toDomain() }

        assertEquals(listOf(true, false, false), receipts.map { it.dateStandIn })
        assertFalse(parse().any { it.toEntity().toDomain().dateStandIn })
        val none = parse(body.replaceFirst("\"id\": -168,", "\"id\": -168, \"dateStandIn\": null,"))
        assertFalse(none.first().toEntity().toDomain().dateStandIn)
    }

    @Test
    fun `the chilled time of a food the server freezes reaches the domain`() {
        val json = body.replaceFirst("\"id\": -168,", "\"id\": -168, \"chilledShelfLifeHours\": 120,")
        val receipts = parse(json).map { it.toEntity().toDomain() }

        assertEquals(120, receipts[0].chilledShelfLifeHours)
        assertNull(receipts[1].chilledShelfLifeHours)
    }
}
