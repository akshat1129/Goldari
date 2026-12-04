package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.RegisterEntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RegisterEntryTypeTest {
    @Test fun signsFollowTheBalanceConvention() {
        assertEquals(1, RegisterEntryType.CREDIT_SALE.sign)
        assertEquals(1, RegisterEntryType.PURCHASE_ON_CREDIT.sign)
        assertEquals(-1, RegisterEntryType.PAYMENT_RECEIVED.sign)
        assertEquals(-1, RegisterEntryType.PAYMENT_MADE.sign)
        assertEquals(-1, RegisterEntryType.DISCOUNT.sign)
        assertEquals(0, RegisterEntryType.OPENING_BALANCE.sign)
    }

    @Test fun onlySalesAndPurchasesCanBeSettledToday() {
        assertTrue(RegisterEntryType.CREDIT_SALE.canBeSettledToday)
        assertTrue(RegisterEntryType.PURCHASE_ON_CREDIT.canBeSettledToday)
        RegisterEntryType.entries
            .filter { it != RegisterEntryType.CREDIT_SALE && it != RegisterEntryType.PURCHASE_ON_CREDIT }
            .forEach { assertFalse(it.name, it.canBeSettledToday) }
    }
}
