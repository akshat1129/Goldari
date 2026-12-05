package com.akshat.staffregister.data.repository

import androidx.room.withTransaction
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.BillEntity
import com.akshat.staffregister.data.local.BillLineEntity
import com.akshat.staffregister.data.local.BillRow
import com.akshat.staffregister.data.local.PartyEntity
import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.domain.BillCustomer
import com.akshat.staffregister.domain.BillDoc
import com.akshat.staffregister.domain.BillLabels
import com.akshat.staffregister.domain.BillMath
import com.akshat.staffregister.domain.BillPayment
import com.akshat.staffregister.domain.BillTotals
import com.akshat.staffregister.domain.Cart
import com.akshat.staffregister.domain.CartLine
import com.akshat.staffregister.domain.RegisterRules
import com.akshat.staffregister.domain.model.BillStatus
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.PaymentMode
import com.akshat.staffregister.domain.model.RegisterEntryType
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** A generated bill: its number and id, to show "Bill #12 saved" and open it. */
data class SavedBill(val id: String, val number: Int)

fun BillLineEntity.toCartLine() = CartLine(itemId, itemName, pricingUnit, packLabel, ratePaise, quantityMilli, amountPaise)

/** A saved bill as it is shown, saved as an image and printed. */
fun BillEntity.toDoc(lines: List<BillLineEntity>) = BillDoc(
    number = billNumber,
    date = billDate,
    time = Dates.timeOfDay(createdAt),
    customerName = customerName,
    lines = lines.map { it.toCartLine() },
    totals = BillTotals(subtotalPaise, discountPaise, roundOffPaise, totalPaise),
    paidMode = paidMode,
    paidPaise = paidPaise,
    cancelled = status == BillStatus.CANCELLED,
    creditPaise = creditPaise
)

/**
 * Bills (scope Section 9). A bill is made once from the cart and never edited; a wrong bill is
 * cancelled and kept. Each change is one transaction with an audit line (entity type "bill").
 */
class BillRepository(private val db: StaffDatabase) {
    private val dao get() = db.billDao()

    fun observeBillsOn(date: String): Flow<List<BillRow>> = dao.observeBillsOn(date)

    fun observeAllBills(): Flow<List<BillRow>> = dao.observeAllBills()

    fun observeBill(id: String): Flow<BillEntity?> = dao.observeBill(id)

    fun observeLines(billId: String): Flow<List<BillLineEntity>> = dao.observeLines(billId)

    suspend fun getBill(id: String): BillEntity? = dao.getBill(id)

    suspend fun lines(billId: String): List<BillLineEntity> = dao.lines(billId)

    suspend fun setImagePath(id: String, path: String?) = dao.setImagePath(id, path)

    /** Paid in full by [mode] (Cash or UPI). */
    suspend fun generate(cart: Cart, mode: PaymentMode, billDate: String, now: Long = System.currentTimeMillis()): SavedBill? =
        generate(cart, BillPayment.Full(mode), billDate, now)

    /**
     * Saves the cart as the next bill, dated [billDate] and settled by [payment]. A Credit or Part
     * paid bill also writes, in the same transaction, a Credit sale for the total in the customer's
     * register and, when part paid, a Payment received for the part paid (scope 11). Both carry the
     * bill's id and the note "Bill #N", so a credit bill never exists without its entries.
     *
     * Returns null when the cart cannot be billed ([BillMath.cartError]), the payment does not fit
     * ([BillMath.paymentError]), or the saved customer has been deleted, archived or is a supplier.
     */
    suspend fun generate(cart: Cart, payment: BillPayment, billDate: String, now: Long = System.currentTimeMillis()): SavedBill? {
        if (BillMath.cartError(cart) != null) return null
        val totals = BillMath.totals(cart.lines, cart.discountPaise)
        if (BillMath.paymentError(cart.customer, payment, totals.totalPaise) != null) return null
        val (paidPaise, creditPaise) = BillMath.split(payment, totals.totalPaise)
        val paidMode = when (payment) {
            is BillPayment.Full -> payment.mode
            is BillPayment.PartPaid -> payment.mode
            BillPayment.Credit -> null
        }
        val id = UUID.randomUUID().toString()
        return db.withTransaction {
            val customer = cart.customer
            var party: PartyEntity? = null
            var name = BillLabels.customerName(customer)
            if (customer is BillCustomer.Party) {
                party = db.registerDao().getParty(customer.partyId) ?: return@withTransaction null
                name = party.name
            }
            val creditParty = party
            if (creditPaise > 0 && (creditParty == null || creditParty.isArchived || creditParty.type != PartyType.CUSTOMER)) {
                return@withTransaction null
            }
            val number = (dao.maxBillNumber() ?: 0) + 1
            val bill = BillEntity(
                id = id, billNumber = number, billDate = billDate, createdAt = now, updatedAt = now,
                partyId = party?.id, customerName = name?.trim()?.replace(Regex("""\s+"""), " "),
                subtotalPaise = totals.subtotalPaise, discountPaise = totals.discountPaise,
                roundOffPaise = totals.roundOffPaise, totalPaise = totals.totalPaise,
                paidPaise = paidPaise, paidMode = paidMode,
                creditPaise = creditPaise, creditBook = if (creditPaise > 0) party?.book else null
            )
            dao.insertBill(bill)
            // An item deleted while the cart waited keeps its copy on the line, without the link.
            val catalogue = db.catalogueDao()
            val liveItems = cart.lines.mapNotNull { it.itemId }.distinct().filter { catalogue.getItem(it) != null }.toSet()
            dao.insertLines(cart.lines.mapIndexed { i, l ->
                BillLineEntity(
                    id = UUID.randomUUID().toString(), billId = id, lineNo = i + 1,
                    itemId = l.itemId?.takeIf { it in liveItems },
                    itemName = l.itemName, pricingUnit = l.pricingUnit, packLabel = l.packLabel,
                    quantityMilli = l.quantityMilli, ratePaise = l.ratePaise, amountPaise = l.amountPaise
                )
            })
            audit(id, "GENERATED", null, describe(bill, cart.lines.size), now)
            if (creditPaise > 0 && creditParty != null) {
                val note = BillLabels.registerNote(number)
                fun entry(type: RegisterEntryType, amount: Long, at: Long) = RegisterEntryEntity(
                    id = UUID.randomUUID().toString(), partyId = creditParty.id, entryDate = billDate, type = type,
                    signedAmountPaise = RegisterRules.signedAmount(type, amount), note = note,
                    createdAt = at, updatedAt = at, billId = id
                )
                // The sale first, then the payment, so the account reads in that order.
                val entries = listOfNotNull(
                    entry(RegisterEntryType.CREDIT_SALE, totals.totalPaise, now),
                    if (paidPaise > 0) entry(RegisterEntryType.PAYMENT_RECEIVED, paidPaise, now + 1) else null
                )
                entries.forEach { e ->
                    db.registerDao().insertEntry(e)
                    db.auditDao().insert(
                        AuditLogEntity(
                            entityType = "register_entry", entityId = e.id, action = "ADDED", beforeValue = null,
                            afterValue = describeEntry(e, creditParty.name), changedAt = now
                        )
                    )
                }
            }
            SavedBill(id, number)
        }
    }

    /**
     * Cancels a bill. It stays in the history, struck through. A credit bill's register entries are
     * removed with it, so the customer's balance is as it was before the bill. False if the bill is
     * missing or already cancelled.
     */
    suspend fun cancel(id: String, now: Long = System.currentTimeMillis()): Boolean = db.withTransaction {
        val bill = dao.getBill(id) ?: return@withTransaction false
        if (bill.status == BillStatus.CANCELLED) return@withTransaction false
        dao.updateBill(bill.copy(status = BillStatus.CANCELLED, updatedAt = now))
        audit(id, "CANCELLED", describe(bill, dao.lines(id).size), null, now)
        val register = db.registerDao()
        register.entriesForBill(id).forEach { e ->
            register.deleteEntry(e.id)
            db.auditDao().insert(
                AuditLogEntity(
                    entityType = "register_entry", entityId = e.id, action = "DELETED",
                    beforeValue = describeEntry(e, bill.customerName), afterValue = "Bill #${bill.billNumber} cancelled",
                    changedAt = now
                )
            )
        }
        true
    }

    private fun describe(b: BillEntity, lineCount: Int): String =
        "Bill #${b.billNumber} ${b.billDate} ${b.customerName ?: "Walk-in"} $lineCount lines " +
            "total ${formatInr(b.totalPaise)}" +
            (b.paidMode?.let { " " + BillLabels.paymentLabel(it) + " " + formatInr(b.paidPaise) } ?: "") +
            (if (b.creditPaise > 0) " credit ${formatInr(b.creditPaise)} ${b.creditBook?.name ?: ""}".trimEnd() else "")

    /** Written like the register's own audit lines. */
    private fun describeEntry(e: RegisterEntryEntity, partyName: String?): String =
        "${e.type.name} ${e.entryDate} ${formatInr(e.signedAmountPaise)}" +
            (e.note?.let { " note=$it" } ?: "") + " party=${partyName ?: e.partyId} bill=${e.billId}"

    private suspend fun audit(id: String, action: String, before: String?, after: String?, now: Long) {
        db.auditDao().insert(
            AuditLogEntity(entityType = "bill", entityId = id, action = action, beforeValue = before, afterValue = after, changedAt = now)
        )
    }
}
