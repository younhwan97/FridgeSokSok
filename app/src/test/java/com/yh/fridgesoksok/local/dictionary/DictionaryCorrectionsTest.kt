package com.yh.fridgesoksok.local.dictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The tracked corrections lists (tools/dictionary), applied as apply_corrections.py does: in file-name
 * order, a row changing only when its name, category and hours are exactly the old ones.
 */
class DictionaryCorrectionsTest {

    private val lists = File("../tools/dictionary").listFiles { f -> f.name.endsWith("-corrections.csv") }
        .orEmpty().sortedBy { it.name }
        .map { list -> list.readLines().drop(1).map { it.split(",") }.filter { it.size == 4 } }

    private fun hoursAfter(name: String, category: String, hours: Int): Int =
        lists.fold(hours) { now, rows ->
            rows.firstOrNull { it[0] == name && it[1] == category && it[2] == now.toString() }?.get(3)?.toInt() ?: now
        }

    @Test
    fun `fresh rice cake, bakery and macarons keep their short date`() {
        // Category 16 also holds 떡 and bakery, and the food type 과자 holds macarons; a frozen product's 180
        // or 362 days on them is a food-safety error. First the value before any list, then the one 1.10 shipped.
        assertTrue(lists.size >= 2)
        assertEquals(24, hoursAfter("콩떡", "16", 4320))
        assertEquals(24, hoursAfter("콩떡", "16", 24))
        assertEquals(24, hoursAfter("모찌", "16", 8688))
        assertEquals(24, hoursAfter("모찌", "16", 24))
        assertEquals(24, hoursAfter("흰찹쌀떡", "16", 8760))
        assertEquals(48, hoursAfter("피자바게트", "16", 48))
        assertEquals(30 * 24, hoursAfter("황치즈마카롱", "16", 720))
        assertEquals(15 * 24, hoursAfter("초코파이", "16", 4320))
        assertEquals(12 * 24, hoursAfter("딸기우유", "2", 288))
    }

    @Test
    fun `a candy the chilled list had shortened carries the receipt rule's value`() {
        assertEquals(360 * 24, hoursAfter("홍삼양갱", "16", 1440))
        assertEquals(360 * 24, hoursAfter("홍삼양갱", "16", 8640))
    }
}
