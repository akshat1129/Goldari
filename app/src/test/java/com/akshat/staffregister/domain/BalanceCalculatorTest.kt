package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.BalanceMeaning
import com.akshat.staffregister.domain.model.LedgerEntry
import com.akshat.staffregister.domain.model.LedgerType.ADVANCE
import com.akshat.staffregister.domain.model.LedgerType.WAGE_EARNED
import com.akshat.staffregister.domain.model.LedgerType.WAGE_PAYMENT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class BalanceCalculatorTest {

    @Test fun workedExampleFromSpec() {
        val entries = listOf(
            LedgerEntry("2026-11-01", ADVANCE, -100_000),
            LedgerEntry("2026-11-02", WAGE_EARNED, 50_000),
            LedgerEntry("2026-11-03", WAGE_EARNED, 50_000),
            LedgerEntry("2026-11-04", WAGE_EARNED, 50_000),
            LedgerEntry("2026-11-30", WAGE_PAYMENT, -50_000)
        )
        assertEquals(listOf(-100_000L, -50_000L, 0L, 50_000L, 0L), BalanceCalculator.runningBalances(entries))
        assertEquals(0L, BalanceCalculator.balance(entries))
    }

    @Test fun advanceFromZeroNeedsWarning() {
        assertEquals(-100_000L, BalanceCalculator.projectedBalance(0, 100_000))
        assertTrue(BalanceCalculator.needsNegativeWarning(0, 100_000))
    }

    @Test fun earnAfterAdvance() = assertEquals(-50_000L, -100_000L + 50_000L)

    @Test fun settleExactlyNeedsNoWarning() {
        assertEquals(0L, BalanceCalculator.projectedBalance(50_000, 50_000))
        assertFalse(BalanceCalculator.needsNegativeWarning(50_000, 50_000))
    }

    @Test fun overpaymentAmount() {
        assertEquals(70_000L, BalanceCalculator.overpaymentPaise(0, 70_000))
        assertEquals(20_000L, BalanceCalculator.overpaymentPaise(50_000, 70_000))
        assertEquals(0L, BalanceCalculator.overpaymentPaise(50_000, 50_000))
    }

    @Test fun meaningLabels() {
        assertEquals(BalanceMeaning.DUE_TO_EMPLOYEE, BalanceCalculator.meaning(1))
        assertEquals(BalanceMeaning.SETTLED, BalanceCalculator.meaning(0))
        assertEquals(BalanceMeaning.ADVANCE_TO_WORK_OFF, BalanceCalculator.meaning(-1))
    }

    @Test fun monthCarryForward() {
        val entries = listOf(
            LedgerEntry("2026-10-15", ADVANCE, -70_000),   // October closes at -700
            LedgerEntry("2026-11-02", WAGE_EARNED, 50_000)
        )
        val oct = BalanceCalculator.monthSummary(entries, YearMonth.of(2026, 10))
        assertEquals(-70_000L, oct.closingPaise)
        val nov = BalanceCalculator.monthSummary(entries, YearMonth.of(2026, 11))
        assertEquals(-70_000L, nov.openingPaise)
        assertEquals(50_000L, nov.wagesEarnedPaise)
        assertEquals(0L, nov.paidPaise)
        assertEquals(-20_000L, nov.closingPaise) // -700 + 500 = -200
    }

    @Test fun monthBoundariesAreInclusiveFirstExclusiveNext() {
        val entries = listOf(
            LedgerEntry("2026-10-31", WAGE_EARNED, 10_000),
            LedgerEntry("2026-11-01", WAGE_EARNED, 20_000),
            LedgerEntry("2026-11-30", WAGE_PAYMENT, -5_000),
            LedgerEntry("2026-12-01", WAGE_EARNED, 40_000)
        )
        val nov = BalanceCalculator.monthSummary(entries, YearMonth.of(2026, 11))
        assertEquals(10_000L, nov.openingPaise)
        assertEquals(20_000L, nov.wagesEarnedPaise)
        assertEquals(5_000L, nov.paidPaise)
        assertEquals(25_000L, nov.closingPaise)
    }
}
