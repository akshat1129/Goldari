package com.akshat.staffregister.domain.model

enum class LedgerType { WAGE_EARNED, WAGE_PAYMENT, ADVANCE, OPENING_BALANCE }

enum class BalanceMeaning { DUE_TO_EMPLOYEE, SETTLED, ADVANCE_TO_WORK_OFF }

/** Minimal view of a ledger row used by the pure balance logic. Date is YYYY-MM-DD. */
data class LedgerEntry(
    val date: String,
    val type: LedgerType,
    val signedAmountPaise: Long
)

data class MonthSummary(
    val openingPaise: Long,
    val wagesEarnedPaise: Long,
    val paidPaise: Long,
    val closingPaise: Long
)
