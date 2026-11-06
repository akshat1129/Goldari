package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.BalanceMeaning
import com.akshat.staffregister.domain.model.LedgerEntry
import com.akshat.staffregister.domain.model.MonthSummary
import java.time.YearMonth

/**
 * Sign convention: positive = shop owes employee, negative = advance to work off.
 * The balance is always derived from entries; it is never stored as the source of truth.
 */
object BalanceCalculator {

    fun balance(entries: List<LedgerEntry>): Long = entries.sumOf { it.signedAmountPaise }

    fun meaning(balancePaise: Long): BalanceMeaning = when {
        balancePaise > 0 -> BalanceMeaning.DUE_TO_EMPLOYEE
        balancePaise < 0 -> BalanceMeaning.ADVANCE_TO_WORK_OFF
        else -> BalanceMeaning.SETTLED
    }

    /** Opening = everything before the month; closing = opening + credits - payments. */
    fun monthSummary(entries: List<LedgerEntry>, month: YearMonth): MonthSummary {
        val start = month.atDay(1).toString()
        val endExclusive = month.plusMonths(1).atDay(1).toString()
        var opening = 0L
        var credits = 0L
        var payments = 0L
        for (e in entries) {
            when {
                e.date < start -> opening += e.signedAmountPaise
                e.date < endExclusive ->
                    if (e.signedAmountPaise >= 0) credits += e.signedAmountPaise
                    else payments += -e.signedAmountPaise
            }
        }
        return MonthSummary(opening, credits, payments, opening + credits - payments)
    }

    /** Balance after paying out [amountPaise] (payments/advances reduce the balance). */
    fun projectedBalance(currentPaise: Long, amountPaise: Long): Long = currentPaise - amountPaise

    fun needsNegativeWarning(currentPaise: Long, amountPaise: Long): Boolean =
        projectedBalance(currentPaise, amountPaise) < 0

    /** How much of the payment exceeds what is currently payable (0 if none). */
    fun overpaymentPaise(currentPaise: Long, amountPaise: Long): Long =
        if (needsNegativeWarning(currentPaise, amountPaise)) amountPaise - maxOf(currentPaise, 0L) else 0L

    /** Running balance after each entry, entries must already be in chronological order. */
    fun runningBalances(entries: List<LedgerEntry>): List<Long> {
        var running = 0L
        return entries.map { running += it.signedAmountPaise; running }
    }
}
