package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.RegisterEntryType
import com.akshat.staffregister.domain.model.RegisterEntryType.CREDIT_SALE
import com.akshat.staffregister.domain.model.RegisterEntryType.DISCOUNT
import com.akshat.staffregister.domain.model.RegisterEntryType.OPENING_BALANCE
import com.akshat.staffregister.domain.model.RegisterEntryType.PAYMENT_RECEIVED
import com.akshat.staffregister.domain.model.RegisterEntryType.SET_OFF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase R3: oldest-first clearing and its marks (scope 7 and 14.2). Amounts in rupees. */
class ClearingTest {
    private fun r(rupees: Long) = rupees * 100

    private fun line(id: String, date: String, type: RegisterEntryType, rupees: Long, settled: Boolean = false, pair: String? = null) =
        ClearingLine(id, date, type, if (type.sign == 0) r(rupees) else type.sign * r(rupees), settled, pair)

    /** The scope's three bills: 27,000 · 12,500 · 36,000. */
    private val bills = listOf(
        line("b1", "2026-12-01", CREDIT_SALE, 27_000),
        line("b2", "2026-12-02", CREDIT_SALE, 12_500),
        line("b3", "2026-12-03", CREDIT_SALE, 36_000)
    )

    @Test fun exactSettlementMarksThePaymentAndTheLastBill() {
        val res = Clearing.clear(bills + line("p", "2026-12-10", PAYMENT_RECEIVED, 75_500))
        assertTrue(res.bills.values.all { it.state == BillState.CLEARED })
        assertEquals(listOf(false, false, true), listOf("b1", "b2", "b3").map { res.bills.getValue(it).marked })
        assertEquals("p", res.bills.getValue("b3").clearedBy)
        assertEquals("2026-12-10", res.bills.getValue("b3").clearedByDate)
        assertEquals("2026-12-03", res.credits.getValue("p").clearedUpTo)
        assertEquals(0L, res.credits.getValue("p").unusedPaise)
        assertTrue(res.openBillIds.isEmpty())
    }

    @Test fun partialSettlementLeavesThe36000BillPartlyPaid() {
        val res = Clearing.clear(bills + line("p", "2026-12-10", PAYMENT_RECEIVED, 50_000))
        assertEquals(BillState.CLEARED, res.bills.getValue("b1").state)
        assertEquals(BillState.CLEARED, res.bills.getValue("b2").state)
        assertTrue(res.bills.getValue("b2").marked)
        assertFalse(res.bills.getValue("b1").marked)
        assertEquals(BillStatus(BillState.PARTLY_PAID, r(25_500)), res.bills.getValue("b3"))
        assertEquals("2026-12-02", res.credits.getValue("p").clearedUpTo)
        assertEquals(setOf("b3"), res.openBillIds)
    }

    @Test fun aDiscountSavedWithThePaymentShowsOnThePayment() {
        val res = Clearing.clear(
            bills + line("p", "2026-12-10", PAYMENT_RECEIVED, 75_000) + line("d", "2026-12-10", DISCOUNT, 500, pair = "p")
        )
        assertTrue(res.bills.values.all { it.state == BillState.CLEARED })
        assertEquals("p", res.bills.getValue("b3").clearedBy)
        assertTrue(res.bills.getValue("b3").marked)
        assertEquals("2026-12-03", res.credits.getValue("p").clearedUpTo)
        assertNull(res.credits.getValue("d").clearedUpTo)
        assertEquals(0L, RegisterBalances.balance(
            (bills + line("p", "2026-12-10", PAYMENT_RECEIVED, 75_000) + line("d", "2026-12-10", DISCOUNT, 500)).map { RegisterLine(it.date, it.type, it.signedAmountPaise) }
        ))
    }

    @Test fun anAdvanceClearsTheNextSaleAutomatically() {
        val paid = bills + line("p", "2026-12-10", PAYMENT_RECEIVED, 80_000)
        assertEquals(r(4_500), Clearing.clear(paid).credits.getValue("p").unusedPaise)
        val res = Clearing.clear(paid + line("b4", "2026-12-11", CREDIT_SALE, 3_000))
        assertEquals(BillState.CLEARED, res.bills.getValue("b4").state)
        assertEquals(r(1_500), res.credits.getValue("p").unusedPaise)
        assertEquals(-r(1_500), RegisterBalances.balance((paid + line("b4", "2026-12-11", CREDIT_SALE, 3_000)).map { RegisterLine(it.date, it.type, it.signedAmountPaise) }))
    }

    @Test fun theOpeningBalanceIsClearedFirst() {
        val res = Clearing.clear(
            listOf(
                line("o", "2026-11-01", OPENING_BALANCE, 12_000),
                line("b", "2026-11-05", CREDIT_SALE, 5_000),
                line("p", "2026-11-10", PAYMENT_RECEIVED, 12_000)
            )
        )
        assertEquals(BillState.CLEARED, res.bills.getValue("o").state)
        assertTrue(res.bills.getValue("o").marked)
        assertEquals(BillState.OPEN, res.bills.getValue("b").state)
    }

    @Test fun anAdvanceOpeningBalancePaysTheFirstBill() {
        val res = Clearing.clear(listOf(line("o", "2026-11-01", OPENING_BALANCE, 500).copy(signedAmountPaise = -r(500)), line("b", "2026-11-05", CREDIT_SALE, 2_000)))
        assertEquals(BillStatus(BillState.PARTLY_PAID, r(1_500)), res.bills.getValue("b"))
    }

    @Test fun settledTodaySalesTakeNoPart() {
        val res = Clearing.clear(listOf(line("s", "2026-12-01", CREDIT_SALE, 20_000, settled = true), line("p", "2026-12-02", PAYMENT_RECEIVED, 1_000)))
        assertTrue(res.bills.isEmpty())
        assertEquals(r(1_000), res.credits.getValue("p").unusedPaise)
    }

    @Test fun aSetOffClearsLikeAPayment() {
        val res = Clearing.clear(listOf(line("b", "2026-12-01", CREDIT_SALE, 5_000), line("s", "2026-12-04", SET_OFF, 3_000)))
        assertEquals(BillStatus(BillState.PARTLY_PAID, r(2_000)), res.bills.getValue("b"))
        assertEquals("2026-12-01", res.credits.getValue("s").partlyTowards)
    }

    @Test fun twoPaymentsEachMarkTheirOwnLastBill() {
        val res = Clearing.clear(
            bills + line("p1", "2026-12-05", PAYMENT_RECEIVED, 39_500) + line("p2", "2026-12-08", PAYMENT_RECEIVED, 36_000)
        )
        assertEquals("p1", res.bills.getValue("b2").clearedBy)
        assertTrue(res.bills.getValue("b2").marked)
        assertEquals("p2", res.bills.getValue("b3").clearedBy)
        assertEquals("2026-12-02", res.credits.getValue("p1").clearedUpTo)
        assertEquals("2026-12-03", res.credits.getValue("p2").clearedUpTo)
    }

    @Test fun aBackDatedBillIsClearedBeforeLaterOnes() {
        // A bill dated before the others is entered last: it is first in line.
        val res = Clearing.clear(
            listOf(line("old", "2026-11-28", CREDIT_SALE, 1_000)) + bills + line("p", "2026-12-10", PAYMENT_RECEIVED, 28_000)
        )
        assertEquals(BillState.CLEARED, res.bills.getValue("old").state)
        assertEquals(BillState.CLEARED, res.bills.getValue("b1").state)
        assertEquals(BillState.OPEN, res.bills.getValue("b2").state)
    }

    @Test fun aPaymentThatOnlyPartlyPaysSaysWhatItWentTowards() {
        val res = Clearing.clear(bills + line("p", "2026-12-10", PAYMENT_RECEIVED, 10_000))
        assertNull(res.credits.getValue("p").clearedUpTo)
        assertEquals("2026-12-01", res.credits.getValue("p").partlyTowards)
    }

    @Test fun previewShowsWhatAPaymentWouldClearAndOffersASmallDiscount() {
        val p = Clearing.preview(bills, r(75_000), "2026-12-10")
        assertEquals(listOf("2026-12-01", "2026-12-02"), p.clearsDates)
        assertEquals("2026-12-03", p.partlyDate)
        assertEquals(r(500), p.partlyLeftPaise)
        assertEquals(r(500), p.discountOfferPaise)
        assertEquals(0L, p.advancePaise)
    }

    @Test fun previewDoesNotOfferALargeRemainder() {
        val p = Clearing.preview(bills, r(50_000), "2026-12-10")
        assertEquals(r(25_500), p.partlyLeftPaise)
        assertEquals(0L, p.discountOfferPaise)
        // Over a tenth of a small bill is not offered either.
        assertEquals(0L, Clearing.preview(listOf(line("b", "2026-12-01", CREDIT_SALE, 1_000)), r(200), "2026-12-02").discountOfferPaise)
    }

    @Test fun previewShowsAnAdvance() {
        val p = Clearing.preview(bills, r(80_000), "2026-12-10")
        assertEquals(3, p.clearsDates.size)
        assertEquals(r(4_500), p.advancePaise)
        assertNull(p.partlyDate)
    }

    @Test fun previewWhenEditingLeavesTheOldPaymentOut() {
        val withPayment = bills + line("p", "2026-12-10", PAYMENT_RECEIVED, 27_000)
        val p = Clearing.preview(withPayment, r(39_500), "2026-12-10", editingId = "p")
        assertEquals(listOf("2026-12-01", "2026-12-02"), p.clearsDates)
    }

    @Test fun localOverdueAfterThreeDays() {
        val sale = listOf(line("s", "2026-12-01", CREDIT_SALE, 300))
        assertEquals(setOf("s"), Clearing.overdueBills(sale, "2026-12-05")) // 4 days old
        assertTrue(Clearing.overdueBills(sale, "2026-12-04").isEmpty())   // 3 days old
        val paid = sale + line("p", "2026-12-02", PAYMENT_RECEIVED, 300)
        assertTrue(Clearing.overdueBills(paid, "2026-12-09").isEmpty())   // cleared, never overdue
        val partly = sale + line("p", "2026-12-02", PAYMENT_RECEIVED, 100)
        assertEquals(setOf("s"), Clearing.overdueBills(partly, "2026-12-09"))
    }

    @Test fun editingAnOldPaymentRecalculatesEveryMark() {
        val before = Clearing.clear(bills + line("p", "2026-12-10", PAYMENT_RECEIVED, 75_500))
        assertEquals(BillState.CLEARED, before.bills.getValue("b3").state)
        val after = Clearing.clear(bills + line("p", "2026-12-10", PAYMENT_RECEIVED, 30_000))
        assertEquals(BillState.OPEN, after.bills.getValue("b3").state)
        assertEquals(BillStatus(BillState.PARTLY_PAID, r(9_500)), after.bills.getValue("b2"))
        assertTrue(after.bills.getValue("b1").marked)
    }
}
