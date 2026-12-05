package com.akshat.staffregister.data.repository

import androidx.room.withTransaction
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.BillEntity
import com.akshat.staffregister.data.local.BillLineEntity
import com.akshat.staffregister.data.local.BillRow
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.domain.BillCustomer
import com.akshat.staffregister.domain.BillDoc
import com.akshat.staffregister.domain.BillLabels
import com.akshat.staffregister.domain.BillMath
import com.akshat.staffregister.domain.BillTotals
import com.akshat.staffregister.domain.Cart
import com.akshat.staffregister.domain.CartLine
import com.akshat.staffregister.domain.model.BillStatus
import com.akshat.staffregister.domain.model.PaymentMode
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
    cancelled = status == BillStatus.CANCELLED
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

    /**
     * Saves the cart as the next bill, dated [billDate] and paid in full by [mode]. Returns null
     * when the cart cannot be billed ([BillMath.cartError]) or its saved party has been deleted.
     */
    suspend fun generate(cart: Cart, mode: PaymentMode, billDate: String, now: Long = System.currentTimeMillis()): SavedBill? {
        if (BillMath.cartError(cart) != null) return null
        val totals = BillMath.totals(cart.lines, cart.discountPaise)
        val id = UUID.randomUUID().toString()
        return db.withTransaction {
            val customer = cart.customer
            var partyId: String? = null
            var name = BillLabels.customerName(customer)
            if (customer is BillCustomer.Party) {
                val party = db.registerDao().getParty(customer.partyId) ?: return@withTransaction null
                partyId = party.id
                name = party.name
            }
            val number = (dao.maxBillNumber() ?: 0) + 1
            val bill = BillEntity(
                id = id, billNumber = number, billDate = billDate, createdAt = now, updatedAt = now,
                partyId = partyId, customerName = name?.trim()?.replace(Regex("""\s+"""), " "),
                subtotalPaise = totals.subtotalPaise, discountPaise = totals.discountPaise,
                roundOffPaise = totals.roundOffPaise, totalPaise = totals.totalPaise,
                paidPaise = totals.totalPaise, paidMode = mode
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
            SavedBill(id, number)
        }
    }

    /** Cancels a bill. It stays in the history, struck through. False if it is missing or already cancelled. */
    suspend fun cancel(id: String, now: Long = System.currentTimeMillis()): Boolean = db.withTransaction {
        val bill = dao.getBill(id) ?: return@withTransaction false
        if (bill.status == BillStatus.CANCELLED) return@withTransaction false
        dao.updateBill(bill.copy(status = BillStatus.CANCELLED, updatedAt = now))
        audit(id, "CANCELLED", describe(bill, dao.lines(id).size), null, now)
        true
    }

    private fun describe(b: BillEntity, lineCount: Int): String =
        "Bill #${b.billNumber} ${b.billDate} ${b.customerName ?: "Walk-in"} $lineCount lines " +
            "total ${formatInr(b.totalPaise)}" + (b.paidMode?.let { " " + BillLabels.paymentLabel(it) } ?: "")

    private suspend fun audit(id: String, action: String, before: String?, after: String?, now: Long) {
        db.auditDao().insert(
            AuditLogEntity(entityType = "bill", entityId = id, action = action, beforeValue = before, afterValue = after, changedAt = now)
        )
    }
}
