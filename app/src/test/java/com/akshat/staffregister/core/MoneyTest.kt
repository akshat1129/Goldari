package com.akshat.staffregister.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun formatsIndianGrouping() {
        assertEquals("₹0", formatInr(0))
        assertEquals("₹500", formatInr(50_000))
        assertEquals("₹12,500", formatInr(1_250_000))
        assertEquals("₹12,34,56,789", formatInr(12_345_678_900))
    }

    @Test fun formatsNegativeAndPaise() {
        assertEquals("-₹700", formatInr(-70_000))
        assertEquals("₹500.50", formatInr(50_050))
        assertEquals("-₹0.05", formatInr(-5))
    }

    @Test fun parsesValidInput() {
        assertEquals(50_000L, parseRupeesToPaise("500"))
        assertEquals(100_050L, parseRupeesToPaise("1,000.5"))
        assertEquals(50_050L, parseRupeesToPaise(" 500.50 "))
    }

    @Test fun rejectsInvalidInput() {
        assertNull(parseRupeesToPaise(""))
        assertNull(parseRupeesToPaise("abc"))
        assertNull(parseRupeesToPaise("12.345"))
        assertNull(parseRupeesToPaise("-5"))
    }
}
