package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.LedgerEntry
import com.akshat.staffregister.domain.model.LedgerType.ADVANCE
import com.akshat.staffregister.domain.model.LedgerType.WAGE_EARNED
import com.akshat.staffregister.domain.model.LedgerType.WAGE_PAYMENT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PayoutInfoTest {
    @Test fun noEntriesMeansNoPayout() = assertNull(PayoutInfo.last(emptyList()))

    @Test fun wagesAloneAreNotPayouts() =
        assertNull(PayoutInfo.last(listOf(LedgerEntry("2026-11-01", WAGE_EARNED, 50_000))))

    @Test fun picksTheLatestPayoutByDate() {
        val entries = listOf(
            LedgerEntry("2026-09-12", WAGE_PAYMENT, -300_000),
            LedgerEntry("2026-10-01", WAGE_EARNED, 50_000),
            LedgerEntry("2026-10-20", ADVANCE, -100_000),
            LedgerEntry("2026-10-25", WAGE_EARNED, 50_000)
        )
        assertEquals(LastPayout("2026-10-20", 100_000), PayoutInfo.last(entries))
    }

    @Test fun agoLabels() {
        assertEquals("today", PayoutInfo.agoLabel(0))
        assertEquals("yesterday", PayoutInfo.agoLabel(1))
        assertEquals("55 days ago", PayoutInfo.agoLabel(55))
    }
}
