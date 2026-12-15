package com.yh.fridgesoksok.local.freshfood

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FrozenFoodTimesTest {

    private val times = FrozenFoodTimes.parse(
        "김치만두\t6480\t1\n찐만두\t4320\t1\n손만두\t4320\t1\n핫도그\t8760\t1\n치즈떡\t8640\n카레돈가스\t1080\n" +
            "냉장김치만두\t6480\t1\n고기만두(대)\t6480\t1\nbad line\n없음\tx\n",
        "# kinds nearly always sold frozen\nending\texcept\n만두\t찐만두|손만두\n핫도그\t\n돈가스\n볶음밥\n"
    )

    @Test
    fun `a name finds its freezer time, ignoring spaces`() {
        assertEquals(6480, times.frozenHours("김치만두"))
        assertEquals(6480, times.frozenHours("김치 만두"))
        assertNull(times.frozenHours("깍두기"))
        assertEquals(8, times.size)
    }

    @Test
    fun `a name ending as the list says is usually frozen, with its exceptions`() {
        assertTrue(times.isUsuallyFrozen("김치만두"))
        assertTrue(times.isUsuallyFrozen("핫도그"))
        assertTrue("a bracketed note is not part of the name", times.isUsuallyFrozen("고기만두(대)"))
        assertFalse("찐만두 is sold chilled", times.isUsuallyFrozen("찐만두"))
        assertFalse(times.isUsuallyFrozen("손만두"))
        assertFalse("not a listed kind", times.isUsuallyFrozen("치즈떡"))
    }

    @Test
    fun `a listed kind is not preset without the mark, without a freezer time or when it says 냉장`() {
        assertFalse("a freezer value under three months from unlabelled products", times.isUsuallyFrozen("카레돈가스"))
        assertEquals("the switch still works for it", 1080, times.frozenHours("카레돈가스"))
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
            File(assets, "usually_frozen.tsv").readText()
        )
    }

    @Test
    fun `the shipped endings are the product lead's list of 15 Dec 2026, as in the server's file`() {
        val listed = listOf("만두", "교자", "볶음밥", "돈까스", "돈가스", "너겟", "핫도그", "감자튀김", "피자", "치즈스틱", "탕수육")
        listed.forEach { assertTrue(it, shipped.endsAsListed("맛있는 $it")) }
        assertTrue(shipped.endsAsListed("김치만두 1kg"))
        assertFalse(shipped.endsAsListed("찐만두"))
        assertFalse(shipped.endsAsListed("손만두"))
        assertFalse("ends in cheese, not pizza", shipped.endsAsListed("피자치즈"))
        val rows = File(assets, "usually_frozen.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertEquals("header and one line per ending, no more", listed.size + 1, rows.size)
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
        // The server does not preset a value under three months that no frozen label backs
        assertFalse(shipped.isUsuallyFrozen("카레돈가스"))
        assertTrue(shipped.size > 5000)
    }
}
