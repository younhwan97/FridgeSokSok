package com.yh.fridgesoksok.local.freshfood

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FrozenFoodTimesTest {

    private val times = FrozenFoodTimes.parse(
        "김치만두\t6480\n찐만두\t4320\n손만두\t4320\n핫도그\t8760\n치즈떡\t8640\n냉장김치만두\t6480\nbad line\n없음\tx\n",
        "# kinds nearly always sold frozen\n만두\t찐만두,손만두\n핫도그\t\n볶음밥\n"
    )

    @Test
    fun `a name finds its freezer time, ignoring spaces`() {
        assertEquals(6480, times.frozenHours("김치만두"))
        assertEquals(6480, times.frozenHours("김치 만두"))
        assertNull(times.frozenHours("깍두기"))
        assertEquals(6, times.size)
    }

    @Test
    fun `a name ending as the list says is usually frozen, with its exceptions`() {
        assertTrue(times.isUsuallyFrozen("김치만두"))
        assertTrue(times.isUsuallyFrozen("핫도그"))
        assertFalse("찐만두 is sold chilled", times.isUsuallyFrozen("찐만두"))
        assertFalse(times.isUsuallyFrozen("손만두"))
        assertFalse("not a listed kind", times.isUsuallyFrozen("치즈떡"))
    }

    @Test
    fun `a listed kind without a freezer time, or one that says 냉장, is not preset`() {
        assertFalse(times.isUsuallyFrozen("새우볶음밥"))
        assertFalse(times.isUsuallyFrozen("냉장 김치만두"))
        assertFalse(times.isUsuallyFrozen(""))
        assertFalse(FrozenFoodTimes.EMPTY.isUsuallyFrozen("김치만두"))
    }

    // The shipped assets (unit tests run with the module directory as the working directory)
    private val assets = File("src/main/assets")
    private val shipped by lazy {
        FrozenFoodTimes.parse(
            File(assets, "frozen_hours.tsv").readText(),
            File(assets, "frozen_name_endings.tsv").readText()
        )
    }

    @Test
    fun `the shipped endings are the product lead's list of 15 Dec 2026, the same as the server's`() {
        val lines = File(assets, "frozen_name_endings.tsv").readLines().filter { it.isNotBlank() }
        assertEquals(
            listOf("만두\t찐만두,손만두", "교자", "볶음밥", "돈까스", "돈가스", "너겟", "핫도그", "감자튀김", "피자", "치즈스틱", "탕수육"),
            lines.map { it.trimEnd('\t') }
        )
    }

    @Test
    fun `the shipped freezer times cover the foods the rule was written for`() {
        assertEquals("about 9 months", 6480, shipped.frozenHours("김치만두"))
        assertTrue(shipped.isUsuallyFrozen("김치만두"))
        assertTrue(shipped.isUsuallyFrozen("핫도그"))
        assertTrue(shipped.isUsuallyFrozen("김치볶음밥"))
        // Switchable, but never preset: 떡 and raw meat or fish are not on the list
        assertTrue(shipped.frozenHours("치즈떡")!! > 24)
        assertFalse(shipped.isUsuallyFrozen("치즈떡"))
        assertFalse(shipped.isUsuallyFrozen("순대"))
        assertTrue(shipped.size > 5000)
    }
}
