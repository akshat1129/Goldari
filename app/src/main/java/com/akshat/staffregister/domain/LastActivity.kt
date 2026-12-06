package com.akshat.staffregister.domain

import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.domain.model.RegisterEntryType
import kotlin.math.abs

/**
 * The short line under a party's name in the Register and Local lists (Phase U1): what happened
 * last and when, so the owner sees at a glance who was written to recently, for example
 * "Bill #7 on credit today" or "paid ₹500 yesterday".
 */
object LastActivity {

    fun describe(
        type: RegisterEntryType,
        signedAmountPaise: Long,
        entryDate: String,
        billNumber: Int?,
        today: String
    ): String {
        val amount = formatInr(abs(signedAmountPaise))
        val what = when (type) {
            RegisterEntryType.CREDIT_SALE ->
                if (billNumber != null) "Bill #$billNumber on credit" else "credit sale $amount"
            RegisterEntryType.PAYMENT_RECEIVED ->
                if (billNumber != null) "paid $amount on Bill #$billNumber" else "paid $amount"
            RegisterEntryType.PURCHASE_ON_CREDIT -> "bought $amount on credit"
            RegisterEntryType.PAYMENT_MADE -> "you paid $amount"
            RegisterEntryType.DISCOUNT -> "discount $amount"
            RegisterEntryType.OPENING_BALANCE -> "opening balance $amount"
            RegisterEntryType.SET_OFF -> "set-off $amount"
        }
        return "$what ${whenText(entryDate, today)}"
    }

    /** "today", "yesterday", or "on 3 Dec" (with the year when it is not this year). */
    fun whenText(entryDate: String, today: String): String {
        val days = Dates.daysBetween(entryDate, today)
        return when {
            days == 0L -> "today"
            days == 1L -> "yesterday"
            entryDate.take(4) == today.take(4) -> "on ${Dates.dayMonth(entryDate)}"
            else -> "on ${Dates.shortDisplay(entryDate)}"
        }
    }
}
