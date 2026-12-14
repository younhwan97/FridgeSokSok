package com.yh.fridgesoksok.presentation.model

import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.fridge.matchesType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StorageChangeTest {

    // The day the tests' foods were bought; a recomputed date is only used when it is not before today
    private val today = LocalDate.of(2026, 11, 8)

    private fun FoodModel.withStorage(storage: Storage) = withStorage(storage, today)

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
    fun `leaving the freezer weeks later keeps the date and asks for a check instead of a date already past`() {
        // 삼겹살 added 1 Oct and frozen; in January its fridge date (4 Oct) is long past
        val frozenSinceOctober = porkBelly.copy(createdAt = "20261001", storage = Storage.FREEZER, expiryDate = "20270129")

        val thawed = frozenSinceOctober.withStorage(Storage.FRIDGE, LocalDate.of(2027, 1, 5))

        assertEquals(Storage.FRIDGE, thawed.storage)
        assertEquals("20270129", thawed.expiryDate)
        assertTrue(thawed.needsDateCheck)
    }

    @Test
    fun `a recomputed date that is today is still used`() {
        val frozen = porkBelly.withStorage(Storage.FREEZER)

        val thawed = frozen.withStorage(Storage.FRIDGE, LocalDate.of(2026, 11, 11))

        assertEquals("20261111", thawed.expiryDate)
        assertFalse(thawed.needsDateCheck)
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

    @Test
    fun `going back to the first storage drops the date check and keeps the first date`() {
        // fridge -> pantry: no pantry time is known, so the date stays and the check is asked
        val moved = porkBelly.withStorage(Storage.PANTRY)
        assertTrue(moved.needsDateCheck)

        val back = moved.withStorage(Storage.FRIDGE)

        assertEquals(Storage.FRIDGE, back.storage)
        assertEquals("20261111", back.expiryDate)
        assertFalse(back.needsDateCheck)
        assertEquals(porkBelly, back)
    }

    @Test
    fun `the check shows only while the storage differs from the first one`() {
        val frozenDumplings = porkBelly.copy(
            itemName = "왕교자", storage = Storage.FREEZER, expiryDate = "20270601",
            shelfLifeHours = null, frozenShelfLifeHours = null
        )

        val inFridge = frozenDumplings.withStorage(Storage.FRIDGE)
        val inPantry = inFridge.withStorage(Storage.PANTRY)
        val backInFreezer = inPantry.withStorage(Storage.FREEZER)

        assertTrue(inFridge.needsDateCheck)
        assertTrue(inPantry.needsDateCheck)
        assertFalse(backInFreezer.needsDateCheck)
        assertEquals(frozenDumplings, backInFreezer)
    }

    @Test
    fun `going back to the first storage puts its date back even after the user set another date`() {
        // The user fixed the date for the pantry; back in the fridge the fridge date applies again
        val inPantry = porkBelly.withStorage(Storage.PANTRY).copy(expiryDate = "20261120", needsDateCheck = false)

        val back = inPantry.withStorage(Storage.FRIDGE)

        assertEquals("20261111", back.expiryDate)
        assertFalse(back.needsDateCheck)
    }

    @Test
    fun `thawing weeks later and freezing again returns the freezer date without a check`() {
        val frozenSinceOctober = porkBelly.copy(createdAt = "20261001", storage = Storage.FREEZER, expiryDate = "20270129")
        val january = LocalDate.of(2027, 1, 5)

        val refrozen = frozenSinceOctober.withStorage(Storage.FRIDGE, january).withStorage(Storage.FREEZER, january)

        assertEquals("20270129", refrozen.expiryDate)
        assertFalse(refrozen.needsDateCheck)
    }

    @Test
    fun `changing the storage keeps the suggested one`() {
        val suggested = porkBelly.copy(suggestedStorage = Storage.FRIDGE)

        assertEquals(Storage.FRIDGE, suggested.withStorage(Storage.FREEZER).suggestedStorage)
        assertEquals(Storage.FRIDGE, suggested.withStorage(Storage.PANTRY).withStorage(Storage.FREEZER).suggestedStorage)
    }
}
