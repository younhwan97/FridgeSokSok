package com.yh.fridgesoksok.presentation.model

import com.yh.fridgesoksok.domain.model.Receipt
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.upload.toUploadFoods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Dates counted from the day an order arrived, and what the choice of that day moves and leaves alone. */
class FoodStartDayTest {

    private val today = LocalDate.of(2026, 12, 25)

    private fun scanned(
        name: String, hours: Int?, frozenHours: Int? = null, storage: Storage? = Storage.FRIDGE,
        receivedOn: LocalDate? = LocalDate.of(2026, 12, 20)
    ) = listOf(
        Receipt(
            id = 1, itemName = name, expirationDescription = "", foodType = "", shelfLifeHours = hours, categoryId = 1,
            count = 1, storage = storage, frozenShelfLifeHours = frozenHours, receivedOn = receivedOn
        )
    ).toUploadFoods(today).single()

    private val dumplings = scanned("고기만두", 120, 8640, receivedOn = LocalDate.of(2026, 12, 21))
    private val chicken = scanned("닭가슴살", 24, 2880)

    @Test
    fun `dumplings sold chilled follow their storage from the arrival day and back`() {
        assertEquals("20261226", dumplings.expiryDate)

        val frozen = dumplings.withStorage(Storage.FREEZER, today)
        assertEquals("20271216", frozen.expiryDate)

        assertEquals("20261226", frozen.withStorage(Storage.FRIDGE, today).expiryDate)
        assertEquals("20261225", frozen.createdAt)
    }

    @Test
    fun `the choice moves the date and the date kept for the first storage`() {
        val frozen = dumplings.withStorage(Storage.FREEZER, today)

        val fromToday = frozen.countedFrom(arrival = false)

        assertEquals("20271220", fromToday.expiryDate)
        assertEquals("20261230", fromToday.withStorage(Storage.FRIDGE, today).expiryDate)
        assertEquals(frozen, fromToday.countedFrom(arrival = true))
    }

    @Test
    fun `a food that starts in the freezer counts its freezer time from the chosen day`() {
        val shrimp = scanned("냉동 새우", 4320, 4320, Storage.FREEZER)

        assertEquals("20270618", shrimp.expiryDate)
        assertEquals("20270623", shrimp.countedFrom(arrival = false).expiryDate)
    }

    @Test
    fun `after the choice a storage change counts from the same day`() {
        val frozen = dumplings.countedFrom(arrival = false).withStorage(Storage.FREEZER, today)

        assertEquals("20271220", frozen.expiryDate)
    }

    @Test
    fun `a date kept without known hours moves with the choice and still asks for a check`() {
        val shrimp = scanned("냉동 새우", 4320, 4320, Storage.FREEZER).withStorage(Storage.FRIDGE, today)
        assertTrue(shrimp.needsDateCheck)

        val fromToday = shrimp.countedFrom(arrival = false)

        assertEquals("20270623", fromToday.expiryDate)
        assertTrue(fromToday.needsDateCheck)
    }

    @Test
    fun `an item without a shelf life is left alone by the choice, also after a look`() {
        val water = scanned("삼다수", null, storage = null)

        assertEquals(water.expiryDate, water.countedFrom(arrival = false).expiryDate)
        val looked = water.copy(needsExpiryInput = false).countedFrom(arrival = false)
        assertEquals("20261225", looked.countedFrom(arrival = true).expiryDate)
    }

    @Test
    fun `a food without an arrival day is left alone by the choice`() {
        val milk = scanned("우유", 240, receivedOn = null)

        assertEquals(milk, milk.countedFrom(arrival = false))
        assertEquals(milk, milk.countedFrom(arrival = true))
    }

    @Test
    fun `a counted date already past is kept and holds saving`() {
        assertEquals("20261221", chicken.expiryDate)
        assertTrue(chicken.needsPastDateLook(today))
        assertTrue(chicken.holdsSaving(today))
        assertFalse(chicken.countedFrom(arrival = false).holdsSaving(today))
    }

    @Test
    fun `a counted date of today is not past`() {
        val beef = scanned("소고기", 120)

        assertEquals("20261225", beef.expiryDate)
        assertFalse(beef.holdsSaving(today))
    }

    @Test
    fun `going to the freezer and back does not drop the hold`() {
        val frozen = chicken.withStorage(Storage.FREEZER, today)
        assertFalse(frozen.holdsSaving(today))

        val back = frozen.withStorage(Storage.FRIDGE, today)

        assertEquals("20261221", back.expiryDate)
        assertTrue(back.holdsSaving(today))
        // Room temperature keeps the date, and so the hold
        assertTrue(chicken.withStorage(Storage.PANTRY, today).withStorage(Storage.FRIDGE, today).holdsSaving(today))
    }

    @Test
    fun `out of the freezer the past date of an order is shown, not hidden behind the freezer date`() {
        val thawed = chicken.withStorage(Storage.FREEZER, today).withStorage(Storage.PANTRY, today)

        assertEquals("20261221", thawed.expiryDate)
        assertTrue(thawed.holdsSaving(today))
    }

    @Test
    fun `a past date the user has seen no longer holds, another past date does`() {
        val seen = chicken.copy(seenDate = chicken.expiryDate)

        assertFalse(seen.holdsSaving(today))
        assertTrue(seen.copy(expiryDate = "20261222").holdsSaving(today))
    }

    @Test
    fun `a food without an arrival day never holds for its date`() {
        val old = scanned("우유", 240, receivedOn = null).copy(expiryDate = "20261201")

        assertFalse(old.holdsSaving(today))
    }

    @Test
    fun `the start day is not part of what is saved`() {
        assertEquals("20261225", dumplings.toDomain().createdAt)
        assertEquals(dumplings.copy(arrivalDate = null, startDate = null).toDomain(), dumplings.toDomain())
    }

    @Test
    fun `a storage change that gives a past date is told apart from one that keeps the date`() {
        val frozen = scanned("고기만두", 120, 8640, receivedOn = LocalDate.of(2026, 12, 15)).withStorage(Storage.FREEZER, today)
        assertFalse(frozen.isPastAfterStorageChange(today))

        // 닭가슴살 preset to the freezer, taken out: its chilled date went by on 21 Dec
        val taken = chicken.copy(storage = Storage.FREEZER, expiryDate = "20270419").withStorage(Storage.FRIDGE, today)
        assertEquals("20261221", taken.expiryDate)
        assertTrue(taken.isPastAfterStorageChange(today))
        assertTrue("also when that date was seen before", taken.copy(seenDate = "20261221").isPastAfterStorageChange(today))
        assertFalse(taken.withStorage(Storage.FREEZER, today).isPastAfterStorageChange(today))

        // The date was kept: the other notice speaks
        val kept = taken.withStorage(Storage.PANTRY, today)
        assertTrue(kept.needsDateCheck)
        assertFalse(kept.isPastAfterStorageChange(today))
        // Past without a storage change, and a date the user set
        assertFalse(chicken.isPastAfterStorageChange(today))
        assertFalse(taken.copy(expiryDate = "20261230", isDateCounted = false).isPastAfterStorageChange(today))
        // Not an order's food
        assertFalse(taken.copy(arrivalDate = null).isPastAfterStorageChange(today))
    }

    // ---- A food the server puts in the freezer and gives a chilled time too ----

    private fun frozenDumplings(chilledHours: Int?, receivedOn: LocalDate?) = listOf(
        Receipt(
            id = 1, itemName = "김치만두", expirationDescription = "", foodType = "", shelfLifeHours = 6480, categoryId = 7,
            count = 1, storage = Storage.FREEZER, frozenShelfLifeHours = 6480, receivedOn = receivedOn,
            chilledShelfLifeHours = chilledHours
        )
    ).toUploadFoods(today).single()

    private val arrival = LocalDate.of(2026, 12, 22)

    @Test
    fun `moved to the fridge it gets its chilled date from today, and back in the freezer the first date`() {
        val frozen = frozenDumplings(120, receivedOn = null)
        assertEquals("20270921", frozen.expiryDate)

        val chilled = frozen.withStorage(Storage.FRIDGE, today)

        assertEquals("20261230", chilled.expiryDate)
        assertFalse(chilled.needsDateCheck)
        assertEquals(frozen, chilled.withStorage(Storage.FREEZER, today))
    }

    @Test
    fun `an order's chilled date counts from the arrival day and moves with the choice`() {
        val frozen = frozenDumplings(120, arrival)
        val chilled = frozen.withStorage(Storage.FRIDGE, today)

        assertEquals("20261227", chilled.expiryDate)
        assertEquals("20261230", chilled.countedFrom(arrival = false).expiryDate)
        assertEquals("20261230", frozen.countedFrom(arrival = false).withStorage(Storage.FRIDGE, today).expiryDate)
        assertEquals(frozen, chilled.withStorage(Storage.FREEZER, today))
    }

    @Test
    fun `without a chilled time the date stays and asks for a check`() {
        for (day in listOf(null, arrival)) {
            val frozen = frozenDumplings(null, day)
            val moved = frozen.withStorage(Storage.FRIDGE, today)

            assertEquals(frozen.expiryDate, moved.expiryDate)
            assertTrue(moved.needsDateCheck)
        }
    }

    @Test
    fun `the chilled time is not used for room temperature`() {
        for (day in listOf(null, arrival)) {
            val frozen = frozenDumplings(120, day)
            val moved = frozen.withStorage(Storage.PANTRY, today)

            assertEquals(frozen.expiryDate, moved.expiryDate)
            assertTrue(moved.needsDateCheck)
        }
    }

    @Test
    fun `by way of room temperature the fridge still gives the chilled date`() {
        val moved = frozenDumplings(120, receivedOn = null).withStorage(Storage.PANTRY, today)
            .withStorage(Storage.FRIDGE, today)

        assertEquals("20261230", moved.expiryDate)
        assertFalse(moved.needsDateCheck)
    }

    @Test
    fun `a chilled date already past is not used on a paper receipt, and shown and held on an order`() {
        val later = LocalDate.of(2027, 1, 10)
        val paper = frozenDumplings(120, receivedOn = null)
        val kept = paper.withStorage(Storage.FRIDGE, later)
        assertEquals(paper.expiryDate, kept.expiryDate)
        assertTrue(kept.needsDateCheck)
        assertFalse(kept.holdsSaving(later))

        val past = frozenDumplings(48, arrival).withStorage(Storage.FRIDGE, today)
        assertEquals("20261224", past.expiryDate)
        assertFalse(past.needsDateCheck)
        assertTrue(past.holdsSaving(today))
        assertTrue(past.isPastAfterStorageChange(today))
    }
}
