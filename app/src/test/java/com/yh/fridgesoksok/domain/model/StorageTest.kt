package com.yh.fridgesoksok.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StorageTest {

    @Test
    fun `server words map to the three storages`() {
        assertEquals(Storage.FRIDGE, Storage.fromValue("냉장"))
        assertEquals(Storage.FREEZER, Storage.fromValue("냉동"))
        assertEquals(Storage.PANTRY, Storage.fromValue("실온"))
        assertEquals(Storage.FREEZER, Storage.fromValue(" 냉동 "))
    }

    @Test
    fun `no value or an unknown one is the fridge`() {
        assertEquals(Storage.FRIDGE, Storage.fromValue(null))
        assertEquals(Storage.FRIDGE, Storage.fromValue(""))
        assertEquals(Storage.FRIDGE, Storage.fromValue("freezer"))
    }

    @Test
    fun `fromValueOrNull keeps an unstated storage unknown`() {
        assertNull(Storage.fromValueOrNull(null))
        assertNull(Storage.fromValueOrNull("freezer"))
        assertEquals(Storage.PANTRY, Storage.fromValueOrNull("실온"))
    }

    @Test
    fun `each storage sends the server's word`() {
        assertEquals(listOf("냉장", "냉동", "실온"), Storage.entries.map { it.value })
    }
}
