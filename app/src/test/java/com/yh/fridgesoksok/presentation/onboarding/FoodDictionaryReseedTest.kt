package com.yh.fridgesoksok.presentation.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When an installed app loads assets/initial.csv into its dictionary again. */
class FoodDictionaryReseedTest {

    @Test
    fun `an install with the old values reloads the dictionary though the row count is the same`() {
        // 1.9 and earlier never recorded a revision, which reads as 1
        assertTrue(needsReseed(dbCount = 127_877, csvCount = 127_877, seededRevision = 1))
    }

    @Test
    fun `a phone seeded by 1_12 takes the six added names though six lines are under the count threshold`() {
        // 1.11 and 1.12 recorded revision 3; 1.13 adds six rows (tools/dictionary/added-2026-12-names.csv)
        assertEquals(4, FOOD_DICTIONARY_REVISION)
        assertTrue(needsReseed(dbCount = 127_877, csvCount = 127_883, seededRevision = 3))
    }

    @Test
    fun `an install already on this revision is left alone`() {
        assertFalse(needsReseed(dbCount = 127_877, csvCount = 127_877, seededRevision = FOOD_DICTIONARY_REVISION))
        assertFalse(needsReseed(dbCount = 127_850, csvCount = 127_877, seededRevision = FOOD_DICTIONARY_REVISION))
    }

    @Test
    fun `a missing or half-filled dictionary is loaded whatever the revision`() {
        assertTrue(needsReseed(dbCount = 0, csvCount = 127_877, seededRevision = FOOD_DICTIONARY_REVISION))
        assertTrue(needsReseed(dbCount = 60_000, csvCount = 127_877, seededRevision = FOOD_DICTIONARY_REVISION))
    }
}
