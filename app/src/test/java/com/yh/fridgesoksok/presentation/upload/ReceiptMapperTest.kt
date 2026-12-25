package com.yh.fridgesoksok.presentation.upload

import com.yh.fridgesoksok.presentation.model.countedFrom
import com.yh.fridgesoksok.domain.model.DateBasis
import com.yh.fridgesoksok.domain.model.Receipt
import com.yh.fridgesoksok.domain.model.Storage
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ReceiptMapperTest {

    private val today = LocalDate.of(2026, 11, 8)

    private fun receipt(name: String, shelfLifeHours: Int?, id: Long? = 1, dateBasis: DateBasis? = null) = Receipt(
        id = id,
        itemName = name,
        expirationDescription = "",
        foodType = "",
        shelfLifeHours = shelfLifeHours,
        categoryId = 1,
        count = 1,
        dateBasis = dateBasis
    )

    @Test
    fun `유통기한이 있는 항목은 오늘부터 보관 시간만큼 더한 날짜가 되어야 한다`() {
        val food = listOf(receipt("삼겹살", shelfLifeHours = 72, id = -168)).toUploadFoods(today).single()

        assertEquals("20261111", food.expiryDate)
        assertFalse(food.needsExpiryInput)
    }

    @Test
    fun `a product frozen only by its name keeps its time as the freezer time, never as a fridge time`() {
        // The server named no storage; 냉동 in the name puts it in the freezer, so its hours are freezer hours
        val food = listOf(receipt("냉동만두", shelfLifeHours = 6480)).toUploadFoods(today).single()

        assertEquals(Storage.FREEZER, food.storage)
        assertNull(food.shelfLifeHours)
        assertEquals(6480, food.frozenShelfLifeHours)
    }

    @Test
    fun `미매칭 항목은 오늘 날짜로 두고 소비기한 입력 필요로 표시해야 한다`() {
        val food = listOf(receipt("삼다수", shelfLifeHours = null, id = null)).toUploadFoods(today).single()

        assertEquals("삼다수", food.itemName)
        assertEquals("20261108", food.expiryDate)
        assertTrue(food.needsExpiryInput)
    }

    @Test
    fun `이름이 없는 항목은 제외해야 한다`() {
        val foods = listOf(receipt("", shelfLifeHours = null), receipt("우유", shelfLifeHours = 24)).toUploadFoods(today)

        assertEquals(listOf("우유"), foods.map { it.itemName })
    }

    @Test
    fun `제조일 기준 항목은 포장 확인 필요로 표시해야 한다`() {
        val foods = listOf(
            receipt("서울우유", shelfLifeHours = 3360, dateBasis = DateBasis.LABEL),
            receipt("삼겹살", shelfLifeHours = 72, dateBasis = DateBasis.SAFETY),
            receipt("삼다수", shelfLifeHours = null, dateBasis = DateBasis.LABEL)
        ).toUploadFoods(today)

        assertEquals(listOf(true, false, false), foods.map { it.needsLabelCheck })
    }

    @Test
    fun `the server's storage presets each item and its hours are kept for a later switch`() {
        val foods = listOf(
            receipt("삼겹살", shelfLifeHours = 72, id = -168).copy(storage = Storage.FRIDGE, frozenShelfLifeHours = 2880),
            receipt("감자", shelfLifeHours = 1008, id = -50).copy(storage = Storage.PANTRY),
            receipt("서울우유", shelfLifeHours = 3360, dateBasis = DateBasis.LABEL)
        ).toUploadFoods(today)

        assertEquals(listOf(Storage.FRIDGE, Storage.PANTRY, Storage.FRIDGE), foods.map { it.storage })
        assertEquals(72, foods[0].shelfLifeHours)
        assertEquals(2880, foods[0].frozenShelfLifeHours)
        assertEquals(null, foods[2].frozenShelfLifeHours)
    }

    @Test
    fun `a line the server matched as frozen starts in the freezer with its freezer time`() {
        val food = listOf(
            receipt("냉동 새우", shelfLifeHours = 4320, id = -90, dateBasis = DateBasis.QUALITY)
                .copy(storage = Storage.FREEZER, frozenShelfLifeHours = 4320)
        ).toUploadFoods(today).single()

        assertEquals(Storage.FREEZER, food.storage)
        assertEquals("20270507", food.expiryDate)
        assertEquals(4320, food.frozenShelfLifeHours)
        assertEquals(null, food.shelfLifeHours)
    }

    @Test
    fun `an unmatched item with 냉동 in its name starts in the freezer`() {
        val foods = listOf(
            receipt("냉동 만두", shelfLifeHours = null, id = null),
            receipt("삼다수", shelfLifeHours = null, id = null)
        ).toUploadFoods(today)

        assertEquals(listOf(Storage.FREEZER, Storage.FRIDGE), foods.map { it.storage })
    }

    @Test
    fun `the storage an item starts with is kept as the suggested one`() {
        val foods = listOf(
            receipt("삼겹살", shelfLifeHours = 72, id = -168).copy(storage = Storage.FRIDGE, frozenShelfLifeHours = 2880),
            receipt("감자", shelfLifeHours = 1008, id = -50).copy(storage = Storage.PANTRY),
            receipt("서울우유", shelfLifeHours = 3360, dateBasis = DateBasis.LABEL),
            receipt("냉동 만두", shelfLifeHours = null, id = null),
            receipt("삼다수", shelfLifeHours = null, id = null)
        ).toUploadFoods(today)

        // 삼다수 has no shelf-life entry: the fridge is only the default there, not a suggestion
        assertEquals(
            listOf(Storage.FRIDGE, Storage.PANTRY, Storage.FRIDGE, Storage.FREEZER, null),
            foods.map { it.suggestedStorage }
        )
    }

    @Test
    fun `a date counts from the day the order arrived`() {
        val order = receipt("두부", shelfLifeHours = 120).copy(receivedOn = LocalDate.of(2026, 12, 20))

        val food = listOf(order).toUploadFoods(LocalDate.of(2026, 12, 23)).single()

        assertEquals("20261225", food.expiryDate)
        // The day the food is registered is still today
        assertEquals("20261223", food.createdAt)
    }

    @Test
    fun `without an arrival day nothing about an item changes`() {
        val food = listOf(receipt("두부", shelfLifeHours = 120)).toUploadFoods(LocalDate.of(2026, 12, 23)).single()

        assertEquals("20261228", food.expiryDate)
        assertNull(food.arrivalDate)
        assertNull(food.startDate)
    }

    @Test
    fun `an arrival day after today is not used`() {
        val order = receipt("두부", shelfLifeHours = 120).copy(receivedOn = LocalDate.of(2026, 12, 24))

        val food = listOf(order).toUploadFoods(LocalDate.of(2026, 12, 23)).single()

        assertEquals("20261228", food.expiryDate)
        assertNull(food.arrivalDate)
    }

    @Test
    fun `an order item without a shelf life still waits for the user's date`() {
        val order = receipt("삼다수", shelfLifeHours = null, id = null).copy(receivedOn = LocalDate.of(2026, 12, 20))

        val food = listOf(order).toUploadFoods(LocalDate.of(2026, 12, 23)).single()

        assertEquals("20261223", food.expiryDate)
        assertTrue(food.needsExpiryInput)
    }

    @Test
    fun `counting from today can be the choice already when a scan comes in`() {
        val order = receipt("두부", shelfLifeHours = 120).copy(receivedOn = LocalDate.of(2026, 12, 20))

        val food = listOf(order).toUploadFoods(LocalDate.of(2026, 12, 23), fromArrival = false).single()

        assertEquals("20261228", food.expiryDate)
        assertEquals("20261225", food.countedFrom(arrival = true).expiryDate)
    }

    @Test
    fun `a date taken from a similar product is marked, one without a shelf life is not`() {
        val foods = listOf(
            receipt("수제 두부", shelfLifeHours = 120).copy(dateStandIn = true),
            receipt("두부", shelfLifeHours = 120),
            receipt("삼다수", shelfLifeHours = null, id = null).copy(dateStandIn = true)
        ).toUploadFoods(today)

        assertEquals(listOf(true, false, false), foods.map { it.dateStandIn })
    }

    @Test
    fun `the chilled time is kept for a food that starts in the freezer, apart from the usual time`() {
        val dumplings = receipt("김치만두", shelfLifeHours = 6480).copy(
            storage = Storage.FREEZER, frozenShelfLifeHours = 6480, chilledShelfLifeHours = 120
        )
        val food = listOf(dumplings).toUploadFoods(today).single()

        assertEquals(120, food.chilledShelfLifeHours)
        assertNull("not a time for 실온", food.shelfLifeHours)
        assertNull(listOf(dumplings.copy(storage = Storage.FRIDGE)).toUploadFoods(today).single().chilledShelfLifeHours)
    }
}
