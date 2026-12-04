package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.domain.model.RegisterEntryType
import com.akshat.staffregister.domain.model.RegisterEntryType.CREDIT_SALE
import com.akshat.staffregister.domain.model.RegisterEntryType.DISCOUNT
import com.akshat.staffregister.domain.model.RegisterEntryType.OPENING_BALANCE
import com.akshat.staffregister.domain.model.RegisterEntryType.PAYMENT_MADE
import com.akshat.staffregister.domain.model.RegisterEntryType.PAYMENT_RECEIVED
import com.akshat.staffregister.domain.model.RegisterEntryType.PURCHASE_ON_CREDIT
import com.akshat.staffregister.domain.model.RegisterEntryType.SET_OFF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase R2: daily page totals, the entry form's checks, party search, linked parties and set-off. */
class DailyPageLogicTest {
    private fun r(rupees: Long) = rupees * 100
    private val today = "2026-12-05"

    // ----- Money in / Money out (scope 5.4) -----

    @Test fun aSampleDayGivesTheSameTotalsAsPaper() {
        val day = listOf(
            RegisterLine(today, CREDIT_SALE, r(27_000)),                       // unsettled: no cash
            RegisterLine(today, CREDIT_SALE, r(1_200), settledToday = true),    // cash in
            RegisterLine(today, PAYMENT_RECEIVED, -r(15_000)),                  // cash in
            RegisterLine(today, PURCHASE_ON_CREDIT, r(8_000)),                  // unsettled: no cash
            RegisterLine(today, PURCHASE_ON_CREDIT, r(2_500), settledToday = true), // cash out
            RegisterLine(today, PAYMENT_MADE, -r(3_000)),                       // cash out
            RegisterLine(today, DISCOUNT, -r(50)),
            RegisterLine(today, OPENING_BALANCE, r(10_000)),
            RegisterLine(today, SET_OFF, -r(3_000))
        )
        assertEquals(DailyTotals(moneyInPaise = r(16_200), moneyOutPaise = r(5_500)), DailyPageLogic.totals(day))
    }

    @Test fun anEmptyDayIsZero() {
        assertEquals(DailyTotals(0, 0), DailyPageLogic.totals(emptyList()))
    }

    @Test fun partlySettledSameDayIsASaleAndAPayment() {
        // Scope 5.3: a 5,000 sale with 2,000 paid at once is a sale plus a payment; 3,000 lands in the register.
        val lines = listOf(RegisterLine(today, CREDIT_SALE, r(5_000)), RegisterLine(today, PAYMENT_RECEIVED, -r(2_000)))
        assertEquals(r(2_000), DailyPageLogic.totals(lines).moneyInPaise)
        assertEquals(r(3_000), RegisterBalances.balance(lines))
    }

    // ----- the entry form's checks -----

    @Test fun savedPartyEntries() {
        val ok = RegisterRules.draftError(PartyType.CUSTOMER, null, CREDIT_SALE, r(500), today, today, settledToday = false)
        assertNull(ok)
        assertNull(RegisterRules.draftError(PartyType.CUSTOMER, null, CREDIT_SALE, r(500), today, today, settledToday = true))
        assertNotNull(RegisterRules.draftError(PartyType.CUSTOMER, null, PURCHASE_ON_CREDIT, r(500), today, today, false))
        assertNotNull(RegisterRules.draftError(PartyType.CUSTOMER, null, PAYMENT_RECEIVED, r(500), today, today, settledToday = true))
        assertNotNull(RegisterRules.draftError(PartyType.SUPPLIER, null, PAYMENT_MADE, 0, today, today, false))
        assertNotNull(RegisterRules.draftError(PartyType.SUPPLIER, null, PAYMENT_MADE, r(5), "2026-12-06", today, false))
        assertNull(RegisterRules.draftError(PartyType.SUPPLIER, null, PAYMENT_MADE, r(5), "2026-11-20", today, false))
    }

    @Test fun oneOffNamesOnlyForGoodsSettledToday() {
        assertNull(RegisterRules.draftError(null, "Walk-in", CREDIT_SALE, r(300), today, today, settledToday = true))
        assertNull(RegisterRules.draftError(null, "Truck driver", PURCHASE_ON_CREDIT, r(300), today, today, settledToday = true))
        assertNotNull(RegisterRules.draftError(null, "Walk-in", CREDIT_SALE, r(300), today, today, settledToday = false))
        assertNotNull(RegisterRules.draftError(null, "Walk-in", PAYMENT_RECEIVED, r(300), today, today, settledToday = false))
        assertNotNull(RegisterRules.draftError(null, "  ", CREDIT_SALE, r(300), today, today, settledToday = true))
        assertNotNull(RegisterRules.draftError(null, null, CREDIT_SALE, r(300), today, today, settledToday = true))
        assertNotNull(RegisterRules.draftError(null, "Walk-in", CREDIT_SALE, 0, today, today, settledToday = true))
    }

    @Test fun setOffsAreNeverMadeFromTheForm() {
        assertNotNull(RegisterRules.draftError(PartyType.CUSTOMER, null, SET_OFF, r(100), today, today, false))
    }

    @Test fun theRememberedChoiceFitsEitherPartyType() {
        assertEquals(CREDIT_SALE, RegisterRules.typeFor(PartyType.CUSTOMER, money = false))
        assertEquals(PAYMENT_RECEIVED, RegisterRules.typeFor(PartyType.CUSTOMER, money = true))
        assertEquals(PURCHASE_ON_CREDIT, RegisterRules.typeFor(PartyType.SUPPLIER, money = false))
        assertEquals(PAYMENT_MADE, RegisterRules.typeFor(PartyType.SUPPLIER, money = true))
    }

    @Test fun aSetOffTypeIsAlwaysNegative() {
        assertEquals(-1, SET_OFF.sign)
        assertFalse(SET_OFF.canBeSettledToday)
        assertEquals(-r(300), RegisterRules.signedAmount(SET_OFF, r(300)))
    }

    // ----- party search -----

    private fun party(id: String, name: String, type: PartyType = PartyType.CUSTOMER, archived: Boolean = false,
                      phone: String? = null, linked: String? = null, balance: Long = 0) =
        PartySummary(id, name, type, RegisterBook.MAIN, phone, null, archived, balance, linked)

    private val parties = listOf(
        party("1", "Sharma Stores"), party("2", "Gupta Oils", PartyType.SUPPLIER), party("3", "Ramesh Sharma"),
        party("4", "Ravi", phone = "98450 12345"), party("5", "Old Sharma", archived = true)
    )

    @Test fun recentPartiesFirstWhenNothingIsTyped() {
        val shown = PartyPickerLogic.suggestions(parties, recentIds = listOf("4", "5", "2"), query = "")
        assertEquals(listOf("Ravi", "Gupta Oils"), shown.map { it.name }) // archived "Old Sharma" left out
    }

    @Test fun typedSearchPutsNameStartsFirstThenRecent() {
        val shown = PartyPickerLogic.suggestions(parties, recentIds = listOf("3"), query = "sha")
        assertEquals(listOf("Sharma Stores", "Ramesh Sharma"), shown.map { it.name })
        assertEquals(listOf("Ravi"), PartyPickerLogic.suggestions(parties, emptyList(), "12345").map { it.name })
        assertTrue(PartyPickerLogic.suggestions(parties, emptyList(), "zzz").isEmpty())
    }

    // ----- linked parties and set-off (scope 5.6) -----

    @Test fun linksJoinOneCustomerAndOneSupplier() {
        val rameshC = party("c", "Ramesh")
        val rameshS = party("s", "Ramesh", PartyType.SUPPLIER)
        assertNull(LinkRules.linkError(rameshC, rameshS))
        assertNotNull(LinkRules.linkError(rameshC, party("x", "Ramesh")))
        assertNotNull(LinkRules.linkError(rameshC, rameshC))
        assertNotNull(LinkRules.linkError(rameshC, rameshS.copy(linkedPartyId = "other")))
        assertNull(LinkRules.linkError(rameshC.copy(linkedPartyId = "s"), rameshS.copy(linkedPartyId = "c")))
    }

    @Test fun linkCandidatesAreTheOtherTypeWithTheSameNameFirst() {
        val me = party("c", "Ramesh")
        val all = listOf(
            me, party("a", "Anand Traders", PartyType.SUPPLIER), party("s", "Ramesh", PartyType.SUPPLIER),
            party("t", "Taken", PartyType.SUPPLIER, linked = "zz"), party("o", "Old", PartyType.SUPPLIER, archived = true),
            party("k", "Kiran")
        )
        assertEquals(listOf("s", "a"), LinkRules.candidates(me, all).map { it.id })
    }

    @Test fun theScopeSetOffExample() {
        // Customer side owes 5,000; the shop owes the supplier side 3,000; set off 3,000.
        val customer = r(5_000)
        val supplier = r(3_000)
        assertEquals(r(2_000), LinkRules.net(customer, supplier))
        val setOff = LinkRules.suggestedSetOff(customer, supplier)
        assertEquals(r(3_000), setOff)
        val customerAfter = RegisterBalances.projected(customer, SET_OFF, setOff)
        val supplierAfter = RegisterBalances.projected(supplier, SET_OFF, setOff)
        assertEquals(r(2_000), customerAfter)
        assertEquals(0L, supplierAfter)
        assertEquals(r(2_000), LinkRules.net(customerAfter, supplierAfter)) // a set-off never changes the overall figure
        // No cash moved.
        assertEquals(DailyTotals(0, 0), DailyPageLogic.totals(listOf(RegisterLine(today, SET_OFF, -setOff), RegisterLine(today, SET_OFF, -setOff))))
    }

    @Test fun noSetOffIsSuggestedUnlessBothSidesAreOutstanding() {
        assertEquals(0L, LinkRules.suggestedSetOff(r(5_000), 0))
        assertEquals(0L, LinkRules.suggestedSetOff(-r(1_000), r(3_000)))
        assertEquals(-r(3_000), LinkRules.net(0, r(3_000)))
    }

    @Test fun aLinkedPartyKeepsItsType() {
        assertTrue(RegisterRules.canChangeType(listOf(OPENING_BALANCE)))
        assertFalse(RegisterRules.canChangeType(listOf(OPENING_BALANCE), linked = true))
        assertFalse(RegisterRules.canChangeType(emptyList(), linked = true))
        assertFalse(RegisterRules.canChangeType(listOf(SET_OFF)))
    }

    @Test fun everyTypeHasAFixedOrOpeningSign() {
        RegisterEntryType.entries.forEach { assertTrue(it.name, it.sign in -1..1) }
    }
}
