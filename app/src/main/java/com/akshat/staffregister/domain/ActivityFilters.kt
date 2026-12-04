package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.LedgerEntry
import com.akshat.staffregister.domain.model.LedgerType
import java.time.YearMonth

enum class ActivityScope { MONTH, ALL, SINCE_LAST_PAYMENT, CUSTOM }

enum class ActivityTypeFilter { ALL, PAYMENTS, WAGES }

/**
 * [indices] are positions in the original entry list that should be shown.
 * [earnedPaise] and [paidPaise] cover the whole date scope (before the type filter), so a
 * "Payments only" view still shows honest totals.
 */
data class ActivityResult(val indices: List<Int>, val earnedPaise: Long, val paidPaise: Long)

object ActivityFilters {

    /** [entries] must be in chronological order (by date, then the order they were recorded). */
    fun apply(
        entries: List<LedgerEntry>,
        scope: ActivityScope,
        typeFilter: ActivityTypeFilter,
        month: YearMonth,
        from: String,
        to: String
    ): ActivityResult {
        val low = if (from <= to) from else to
        val high = if (from <= to) to else from
        val monthStart = month.atDay(1).toString()
        val monthEndExclusive = month.plusMonths(1).atDay(1).toString()
        // -1 when there has never been a payout, which makes "since last payment" show everything.
        val lastPayoutIndex = entries.indexOfLast { isPayout(it.type) }

        val inScope = entries.indices.filter { i ->
            val e = entries[i]
            when (scope) {
                ActivityScope.MONTH -> e.date >= monthStart && e.date < monthEndExclusive
                ActivityScope.ALL -> true
                ActivityScope.SINCE_LAST_PAYMENT -> i > lastPayoutIndex
                ActivityScope.CUSTOM -> e.date >= low && e.date <= high
            }
        }

        var earned = 0L
        var paid = 0L
        inScope.forEach { i ->
            val signed = entries[i].signedAmountPaise
            if (signed >= 0) earned += signed else paid += -signed
        }

        val shown = inScope.filter { matches(entries[it].type, typeFilter) }
        return ActivityResult(shown, earned, paid)
    }

    private fun isPayout(type: LedgerType) = type == LedgerType.WAGE_PAYMENT || type == LedgerType.ADVANCE

    private fun matches(type: LedgerType, filter: ActivityTypeFilter) = when (filter) {
        ActivityTypeFilter.ALL -> true
        ActivityTypeFilter.PAYMENTS -> isPayout(type)
        ActivityTypeFilter.WAGES -> type == LedgerType.WAGE_EARNED
    }
}
