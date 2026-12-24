package com.yh.fridgesoksok.local.dictionary

import com.yh.fridgesoksok.local.freshfood.FrozenFoodTimes
import com.yh.fridgesoksok.presentation.onboarding.parseFoodCsvLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The bare names 1.13 adds to the dictionary (tools/dictionary/added-2026-12-names.csv, whole rows as
 * initial.csv writes them), read with the parser the app seeds its dictionary with.
 */
class AddedDictionaryNamesTest {

    private val added = File("../tools/dictionary").listFiles { f -> f.name.endsWith("-names.csv") }
        .orEmpty().sortedBy { it.name }
        .flatMap { it.readLines().drop(1) }.filter { it.isNotBlank() }
        .map { line -> checkNotNull(parseFoodCsvLine(line)) { "not a dictionary row: $line" } }
        .associateBy { it.itemName }

    private val assets = File("src/main/assets")
    private val freezer = FrozenFoodTimes.parse(
        File(assets, "frozen_hours.tsv").readText(), File(assets, "usually_frozen.tsv").readText()
    )

    @Test
    fun `the six names carry the receipt rule's value and a category`() {
        assertEquals(setOf("만두", "볶음밥", "소시지", "슬라이스치즈", "라면", "식빵"), added.keys)
        assertEquals(40 * 24, added.getValue("소시지").hours)
        assertEquals(11, added.getValue("소시지").categoryId)
        assertEquals(180 * 24, added.getValue("슬라이스치즈").hours)
        assertEquals(6, added.getValue("슬라이스치즈").categoryId)
        assertEquals(365 * 24, added.getValue("라면").hours)
        assertEquals(12, added.getValue("라면").categoryId)
        assertEquals(5 * 24, added.getValue("식빵").hours)
        assertEquals(3, added.getValue("식빵").categoryId)
        // The chilled value; the freezer time is in frozen_hours.tsv
        assertEquals(24, added.getValue("만두").hours)
        assertEquals(7, added.getValue("만두").categoryId)
        assertEquals(8, added.getValue("볶음밥").hours)
        assertEquals(14, added.getValue("볶음밥").categoryId)
    }

    @Test
    fun `만두 and 볶음밥 arrive as 냉동 with nine months, as 김치만두 does`() {
        for (name in listOf("만두", "볶음밥")) {
            assertEquals(name, freezer.frozenHours("김치만두"), freezer.frozenHours(name))
            assertTrue(name, freezer.isUsuallyFrozen(name))
        }
        for (name in listOf("소시지", "슬라이스치즈", "라면", "식빵")) assertFalse(name, freezer.isUsuallyFrozen(name))
    }

    @Test
    fun `a line that is not name, hours, category is not a food`() {
        assertEquals(null, parseFoodCsvLine("name,hours,categoryId"))
        assertEquals(null, parseFoodCsvLine("만두,24"))
        assertEquals(null, parseFoodCsvLine(""))
        assertEquals("만두", parseFoodCsvLine(" 만두 , 24 , 7 ")?.itemName)
    }
}
