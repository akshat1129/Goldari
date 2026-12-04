package com.akshat.staffregister.domain

import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.domain.model.RegisterEntryType

/**
 * One register entry as the clearing rules see it. [pairedEntryId] matters only for a discount let
 * go with a payment: the discount's clearing is shown on that payment, as on paper.
 */
data class ClearingLine(
    val id: String,
    val date: String,
    val type: RegisterEntryType,
    val signedAmountPaise: Long,
    val settledToday: Boolean = false,
    val pairedEntryId: String? = null
)

enum class BillState { OPEN, PARTLY_PAID, CLEARED }

/**
 * A bill (unsettled sale or purchase on credit, or a positive opening balance).
 * [clearedBy] is the payment (or set-off) that finished it; [marked] is true on the last bill that
 * payment cleared: the paper's ✓ "cleared by payment of …".
 */
data class BillStatus(
    val state: BillState,
    val duePaise: Long,
    val clearedBy: String? = null,
    val clearedByDate: String? = null,
    val marked: Boolean = false
)

/**
 * A payment, discount, set-off or negative opening balance. [clearedUpTo] is the date of the last
 * bill it fully cleared (the paper's ✓ "cleared up to …"); [partlyTowards] the date of the bill it
 * went towards without clearing; [unusedPaise] what is left over as an advance.
 */
data class CreditStatus(
    val clearedUpTo: String? = null,
    val lastClearedBillId: String? = null,
    val partlyTowards: String? = null,
    val unusedPaise: Long = 0L
)

data class ClearingResult(val bills: Map<String, BillStatus>, val credits: Map<String, CreditStatus>) {
    /** Bills not yet fully paid, for the "Open bills" filter. */
    val openBillIds: Set<String> get() = bills.filterValues { it.state != BillState.CLEARED }.keys
}

/** What a payment being typed would do, shown before saving (scope 6.2 and 7.3). */
data class PaymentPreview(
    /** Dates of the bills it clears fully, oldest first. */
    val clearsDates: List<String>,
    /** The bill it reaches but does not finish: its date and what would still be due. */
    val partlyDate: String?,
    val partlyLeftPaise: Long,
    /** What is left over as an advance. */
    val advancePaise: Long,
    /** A small remainder the owner may let go as a discount (0 = not offered). */
    val discountOfferPaise: Long
)

/**
 * Oldest-first clearing (scope 7.1): bills in date order are paid by credits in date order. Always
 * worked out fresh from the entries, so edits and deletes never leave stale marks. Entries settled
 * the same day never reach the register, so they take no part.
 */
object Clearing {

    /** At most this much may be offered as a discount, and never more than a tenth of the bill. */
    const val DISCOUNT_OFFER_LIMIT_PAISE = 100_000L

    /** A Local bill still not cleared this many days after its date is overdue (scope 5.5). */
    const val OVERDUE_AFTER_DAYS = 3L

    fun isBill(l: ClearingLine) = !l.settledToday && l.signedAmountPaise > 0

    fun isCredit(l: ClearingLine) = !l.settledToday && l.signedAmountPaise < 0

    /** [lines] must be in register order: date, then the order they were written. */
    fun clear(lines: List<ClearingLine>): ClearingResult {
        val bills = lines.filter(::isBill)
        val credits = lines.filter(::isCredit)
        val ids = lines.map { it.id }.toSet()
        val byId = lines.associateBy { it.id }
        // A discount saved with a payment shows its clearing on that payment.
        fun owner(c: ClearingLine): String =
            if (c.type == RegisterEntryType.DISCOUNT && c.pairedEntryId != null && c.pairedEntryId in ids) c.pairedEntryId else c.id

        val left = credits.map { -it.signedAmountPaise }.toLongArray()
        var ci = 0
        val billOut = LinkedHashMap<String, BillStatus>()
        val partly = HashMap<String, String>() // credit owner -> bill date it went towards
        for (bill in bills) {
            var due = bill.signedAmountPaise
            var paidAny = false
            var finisher: ClearingLine? = null
            while (due > 0 && ci < credits.size) {
                val take = minOf(due, left[ci])
                due -= take
                left[ci] -= take
                paidAny = true
                if (due == 0L) finisher = credits[ci] else partly[owner(credits[ci])] = bill.date
                if (left[ci] == 0L) ci++
            }
            billOut[bill.id] = when {
                due == 0L -> {
                    val f = finisher!!
                    val o = owner(f)
                    BillStatus(BillState.CLEARED, 0, o, byId[o]?.date ?: f.date)
                }
                paidAny -> BillStatus(BillState.PARTLY_PAID, due)
                else -> BillStatus(BillState.OPEN, due)
            }
        }

        // The ✓ goes on the last bill each payment cleared.
        val lastByOwner = LinkedHashMap<String, String>()
        billOut.forEach { (billId, s) -> s.clearedBy?.let { lastByOwner[it] = billId } }
        lastByOwner.forEach { (_, billId) -> billOut[billId] = billOut.getValue(billId).copy(marked = true) }
        val billDate = bills.associate { it.id to it.date }

        val unusedByOwner = HashMap<String, Long>()
        credits.forEachIndexed { i, c -> if (left[i] > 0) unusedByOwner.merge(owner(c), left[i], Long::plus) }
        val creditOut = credits.associate { c ->
            val last = lastByOwner[c.id]
            c.id to CreditStatus(
                clearedUpTo = last?.let { billDate[it] },
                lastClearedBillId = last,
                partlyTowards = if (last == null) partly[c.id] else null,
                unusedPaise = unusedByOwner[c.id] ?: 0L
            )
        }
        return ClearingResult(billOut, creditOut)
    }

    /**
     * What a payment of [amountPaise] dated [date] would clear. [editingId] is the payment being
     * edited (left out first). The new payment goes after everything else on its date.
     */
    fun preview(lines: List<ClearingLine>, amountPaise: Long, date: String, editingId: String? = null): PaymentPreview {
        val newId = "\u0000preview"
        val others = lines.filter { it.id != editingId && !(it.type == RegisterEntryType.DISCOUNT && it.pairedEntryId == editingId && editingId != null) }
        val insertAt = others.indexOfFirst { it.date > date }.let { if (it < 0) others.size else it }
        val withNew = others.toMutableList().apply {
            add(insertAt, ClearingLine(newId, date, RegisterEntryType.PAYMENT_RECEIVED, -amountPaise))
        }
        val before = clear(others)
        val after = clear(withNew)
        val billLines = withNew.filter(::isBill).associateBy { it.id }
        // The net effect: bills that become cleared, and the one whose due goes down without clearing.
        val clears = after.bills.filter { (id, s) -> s.state == BillState.CLEARED && before.bills[id]?.state != BillState.CLEARED }
            .keys.mapNotNull { billLines[it]?.date }
        // The bill this payment reached but did not finish (if any).
        val reached = after.bills.entries.firstOrNull { (id, s) ->
            s.state == BillState.PARTLY_PAID && (before.bills[id]?.duePaise ?: 0L) != s.duePaise
        }
        val partlyLeft = reached?.value?.duePaise ?: 0L
        val partlyBill = reached?.let { billLines[it.key] }
        val offer = if (partlyBill != null && partlyLeft <= DISCOUNT_OFFER_LIMIT_PAISE && partlyLeft * 10 <= partlyBill.signedAmountPaise) partlyLeft else 0L
        return PaymentPreview(
            clearsDates = clears,
            partlyDate = partlyBill?.date,
            partlyLeftPaise = partlyLeft,
            advancePaise = after.credits[newId]?.unusedPaise ?: 0L,
            discountOfferPaise = offer
        )
    }

    /** Overdue: a bill still not fully paid more than [OVERDUE_AFTER_DAYS] days after its date. */
    fun isOverdue(billDate: String, state: BillState, today: String): Boolean =
        state != BillState.CLEARED && Dates.daysBetween(billDate, today) > OVERDUE_AFTER_DAYS

    /** Ids of overdue bills in [lines] (for a Local party). */
    fun overdueBills(lines: List<ClearingLine>, today: String): Set<String> {
        val result = clear(lines)
        val dates = lines.associate { it.id to it.date }
        return result.bills.filter { (id, s) -> isOverdue(dates.getValue(id), s.state, today) }.keys
    }
}
