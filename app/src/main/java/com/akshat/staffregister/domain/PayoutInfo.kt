package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.LedgerEntry
import com.akshat.staffregister.domain.model.LedgerType

data class LastPayout(val date: String, val amountPaise: Long)

object PayoutInfo {
    /** The most recent money handed to the employee (wage payment or advance), by date. */
    fun last(entries: List<LedgerEntry>): LastPayout? =
        entries
            .filter { it.type == LedgerType.WAGE_PAYMENT || it.type == LedgerType.ADVANCE }
            .sortedBy { it.date }
            .lastOrNull()
            ?.let { LastPayout(it.date, -it.signedAmountPaise) }

    fun agoLabel(days: Long): String = when {
        days <= 0 -> "today"
        days == 1L -> "yesterday"
        else -> "$days days ago"
    }
}
