package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.LedgerEntry
import com.akshat.staffregister.domain.model.LedgerType.ADVANCE
import com.akshat.staffregister.domain.model.LedgerType.OPENING_BALANCE
import com.akshat.staffregister.domain.model.LedgerType.WAGE_EARNED
import com.akshat.staffregister.domain.model.LedgerType.WAGE_PAYMENT
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class ActivityFiltersTest {
    // chronological, like the database returns them
    private val entries = listOf(
        LedgerEntry("2026-09-10", WAGE_EARNED, 50_000),    // 0
        LedgerEntry("2026-09-20", WAGE_PAYMENT, -30_000),  // 1
        LedgerEntry("2026-10-01", WAGE_EARNED, 50_000),    // 2
        LedgerEntry("2026-10-02", WAGE_EARNED, 25_000),    // 3
        LedgerEntry("2026-10-15", ADVANCE, -10_000),       // 4
        LedgerEntry("2026-10-20", WAGE_EARNED, 50_000),    // 5
        LedgerEntry("2026-11-03", WAGE_EARNED, 50_000)     // 6
    )
    private val oct = YearMonth.of(2026, 10)

    private fun run(
        scope: ActivityScope,
        type: ActivityTypeFilter = ActivityTypeFilter.ALL,
        from: String = "2026-09-15",
        to: String = "2026-10-05"
    ) = ActivityFilters.apply(entries, scope, type, oct, from, to)

    @Test fun monthShowsOnlyThatMonth() {
        val r = run(ActivityScope.MONTH)
        assertEquals(listOf(2, 3, 4, 5), r.indices)
        assertEquals(125_000L, r.earnedPaise)
        assertEquals(10_000L, r.paidPaise)
    }

    @Test fun allTimeShowsEverything() {
        val r = run(ActivityScope.ALL)
        assertEquals((0..6).toList(), r.indices)
        assertEquals(225_000L, r.earnedPaise)
        assertEquals(40_000L, r.paidPaise)
    }

    @Test fun sinceLastPaymentListsOnlyWagesAfterTheLatestPayout() {
        val r = run(ActivityScope.SINCE_LAST_PAYMENT)
        assertEquals(listOf(5, 6), r.indices)
        assertEquals(100_000L, r.earnedPaise)
        assertEquals(0L, r.paidPaise)
    }

    @Test fun sinceLastPaymentWithNoPayoutShowsEverything() {
        val wagesOnly = entries.filter { it.type == WAGE_EARNED }
        val r = ActivityFilters.apply(wagesOnly, ActivityScope.SINCE_LAST_PAYMENT, ActivityTypeFilter.ALL, oct, "", "")
        assertEquals(wagesOnly.indices.toList(), r.indices)
    }

    @Test fun customRangeIsInclusiveOnBothEnds() {
        val r = run(ActivityScope.CUSTOM, from = "2026-09-20", to = "2026-10-02")
        assertEquals(listOf(1, 2, 3), r.indices)
    }

    @Test fun customRangeWorksWhenFromAndToAreSwapped() {
        val r = run(ActivityScope.CUSTOM, from = "2026-10-02", to = "2026-09-20")
        assertEquals(listOf(1, 2, 3), r.indices)
    }

    @Test fun paymentsFilterHidesWagesButKeepsHonestTotals() {
        val r = run(ActivityScope.ALL, ActivityTypeFilter.PAYMENTS)
        assertEquals(listOf(1, 4), r.indices)
        assertEquals(225_000L, r.earnedPaise) // totals still cover the whole scope
        assertEquals(40_000L, r.paidPaise)
    }

    @Test fun wagesFilterHidesPayments() {
        val r = run(ActivityScope.MONTH, ActivityTypeFilter.WAGES)
        assertEquals(listOf(2, 3, 5), r.indices)
    }

    @Test fun openingBalanceAppearsOnlyUnderAll() {
        val withOpening = listOf(LedgerEntry("2026-10-01", OPENING_BALANCE, 10_000)) + entries.drop(2)
        val all = ActivityFilters.apply(withOpening, ActivityScope.MONTH, ActivityTypeFilter.ALL, oct, "", "")
        val payments = ActivityFilters.apply(withOpening, ActivityScope.MONTH, ActivityTypeFilter.PAYMENTS, oct, "", "")
        val wages = ActivityFilters.apply(withOpening, ActivityScope.MONTH, ActivityTypeFilter.WAGES, oct, "", "")
        assertEquals(true, 0 in all.indices)
        assertEquals(false, 0 in payments.indices)
        assertEquals(false, 0 in wages.indices)
    }

    @Test fun emptyHistoryGivesEmptyResult() {
        val r = ActivityFilters.apply(emptyList(), ActivityScope.ALL, ActivityTypeFilter.ALL, oct, "", "")
        assertEquals(emptyList<Int>(), r.indices)
        assertEquals(0L, r.earnedPaise)
    }
}
