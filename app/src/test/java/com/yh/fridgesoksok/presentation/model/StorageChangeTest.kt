package com.yh.fridgesoksok.presentation.model

import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.fridge.matchesType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageChangeTest {

    // 삼겹살 bought on 8 Nov 2026: 3 days in the fridge, 120 days in the freezer (FoodKeeper values)
    private val porkBelly = FoodModel(
        id = "1",
        fridgeId = "",
        itemName = "삼겹살",
        expiryDate = "20261111",
        categoryId = 11,
        createdAt = "20261108",
        shelfLifeHours = 72,
        frozenShelfLifeHours = 2880
    )

    @Test
    fun `moving to the freezer counts the freezer time from the day the food was added`() {
        val frozen = porkBelly.withStorage(Storage.FREEZER)

        assertEquals(Storage.FREEZER, frozen.storage)
        assertEquals("20270308", frozen.expiryDate)
    }

    @Test
    fun `moving back out of the freezer puts the fridge date back`() {
        val back = porkBelly.withStorage(Storage.FREEZER).withStorage(Storage.FRIDGE)

        assertEquals(Storage.FRIDGE, back.storage)
        assertEquals("20261111", back.expiryDate)
    }

    @Test
    fun `without a freezer time the date stays`() {
        val milk = porkBelly.copy(itemName = "우유", frozenShelfLifeHours = null)

        val frozen = milk.withStorage(Storage.FREEZER)

        assertEquals(Storage.FREEZER, frozen.storage)
        assertEquals("20261111", frozen.expiryDate)
    }

    @Test
    fun `a saved food with no known hours keeps its date`() {
        val saved = porkBelly.copy(shelfLifeHours = null, frozenShelfLifeHours = null, expiryDate = "20261120")

        assertEquals("20261120", saved.withStorage(Storage.FREEZER).expiryDate)
        assertEquals("20261120", saved.withStorage(Storage.FREEZER).withStorage(Storage.FRIDGE).expiryDate)
    }

    @Test
    fun `fridge and pantry share one value, so switching between them keeps the date`() {
        val pantry = porkBelly.copy(expiryDate = "20261201").withStorage(Storage.PANTRY)

        assertEquals(Storage.PANTRY, pantry.storage)
        assertEquals("20261201", pantry.expiryDate)
    }

    @Test
    fun `the same storage changes nothing`() {
        assertSame(porkBelly, porkBelly.withStorage(Storage.FRIDGE))
    }

    @Test
    fun `a computed date no longer needs the user's input`() {
        val unmatched = porkBelly.copy(needsExpiryInput = true)

        assertFalse(unmatched.withStorage(Storage.FREEZER).needsExpiryInput)
        assertTrue(unmatched.copy(frozenShelfLifeHours = null).withStorage(Storage.FREEZER).needsExpiryInput)
    }

    @Test
    fun `a date that could not be moved asks the user to check it`() {
        // A frozen product with no fridge time: moved to the fridge it keeps its months-long freezer date
        val frozenDumplings = porkBelly.copy(
            itemName = "왕교자", storage = Storage.FREEZER, expiryDate = "20270601",
            shelfLifeHours = null, frozenShelfLifeHours = null
        )

        val moved = frozenDumplings.withStorage(Storage.FRIDGE)

        assertEquals("20270601", moved.expiryDate)
        assertTrue(moved.needsDateCheck)
        assertTrue(porkBelly.copy(frozenShelfLifeHours = null).withStorage(Storage.FREEZER).needsDateCheck)
        assertTrue(porkBelly.withStorage(Storage.PANTRY).needsDateCheck)
    }

    @Test
    fun `a date that was moved needs no check`() {
        assertFalse(porkBelly.needsDateCheck)
        assertFalse(porkBelly.withStorage(Storage.FREEZER).needsDateCheck)
        // pantry (kept, check) -> freezer (computed): the earlier request is dropped
        assertFalse(porkBelly.withStorage(Storage.PANTRY).withStorage(Storage.FREEZER).needsDateCheck)
    }

    @Test
    fun `the 냉동 filter shows foods kept in the freezer and foods of the old 냉동 category`() {
        val inFreezer = porkBelly.copy(storage = Storage.FREEZER)
        val frozenCategory = porkBelly.copy(categoryId = Type.Frozen.id)

        assertTrue(inFreezer.matchesType(Type.Frozen))
        assertTrue(frozenCategory.matchesType(Type.Frozen))
        assertFalse(porkBelly.matchesType(Type.Frozen))
        assertTrue(inFreezer.matchesType(Type.Meat))
        assertTrue(porkBelly.matchesType(Type.All))
    }
}
