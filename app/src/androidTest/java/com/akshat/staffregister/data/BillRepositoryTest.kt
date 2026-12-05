package com.akshat.staffregister.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.akshat.staffregister.data.local.PartyEntity
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.data.repository.BillRepository
import com.akshat.staffregister.data.repository.CatalogueRepository
import com.akshat.staffregister.data.repository.toDoc
import com.akshat.staffregister.domain.BillCustomer
import com.akshat.staffregister.domain.BillMath
import com.akshat.staffregister.domain.Cart
import com.akshat.staffregister.domain.ItemDraft
import com.akshat.staffregister.domain.LineInput
import com.akshat.staffregister.domain.model.BillStatus
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.PaymentMode
import com.akshat.staffregister.domain.model.PricingUnit
import com.akshat.staffregister.domain.model.RegisterBook
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Bills (Phase B2) against a real Room database. */
@RunWith(AndroidJUnit4::class)
class BillRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: StaffDatabase
    private lateinit var bills: BillRepository
    private lateinit var catalogue: CatalogueRepository
    private lateinit var sugarId: String
    private lateinit var bagId: String

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, StaffDatabase::class.java).build()
        bills = BillRepository(db)
        catalogue = CatalogueRepository(db)
        sugarId = catalogue.addItem(ItemDraft("Sugar (loose)", null, PricingUnit.KG, null, 4_400))!!
        bagId = catalogue.addItem(ItemDraft("Rice 25 kg bag", null, PricingUnit.PACK, "bag", 115_000))!!
    }

    @After fun tearDown() = db.close()

    private fun line(itemId: String, unit: PricingUnit, rate: Long, q: Long, name: String, label: String? = null) =
        BillMath.buildLine(LineInput(itemId, name, unit, label, rate, false, q, null)).first!!

    /** The scope's example bill: 2.5 kg sugar and one bag of rice, ₹10 off. */
    private fun exampleCart(customer: BillCustomer = BillCustomer.WalkIn) = Cart(
        customer,
        listOf(
            line(sugarId, PricingUnit.KG, 4_400, 2_500, "Sugar (loose)"),
            line(bagId, PricingUnit.PACK, 115_000, 1_000, "Rice 25 kg bag", "bag")
        ),
        discountPaise = 1_000
    )

    private suspend fun audit() = db.backupDao().audit().filter { it.entityType == "bill" }

    @Test fun generatingSavesTheBillItsLinesAndAnAuditLine() = runBlocking {
        val saved = bills.generate(exampleCart(), PaymentMode.CASH, "2026-12-05", now = 1_000)!!
        assertEquals(1, saved.number)

        val bill = db.billDao().getBill(saved.id)!!
        assertEquals("2026-12-05", bill.billDate)
        assertNull(bill.customerName)
        assertEquals(126_000L, bill.subtotalPaise)
        assertEquals(1_000L, bill.discountPaise)
        assertEquals(0L, bill.roundOffPaise)
        assertEquals(125_000L, bill.totalPaise)
        assertEquals(125_000L, bill.paidPaise)
        assertEquals(PaymentMode.CASH, bill.paidMode)
        assertEquals(0L, bill.creditPaise)
        assertEquals(BillStatus.ACTIVE, bill.status)

        val lines = db.billDao().lines(saved.id)
        assertEquals(listOf(1, 2), lines.map { it.lineNo })
        assertEquals(listOf("Sugar (loose)", "Rice 25 kg bag"), lines.map { it.itemName })
        assertEquals(listOf(11_000L, 115_000L), lines.map { it.amountPaise })
        assertEquals(listOf(2_500L, 1_000L), lines.map { it.quantityMilli })
        assertEquals("bag", lines[1].packLabel)

        val row = bills.observeBillsOn("2026-12-05").first().single()
        assertEquals(2, row.lineCount)
        assertEquals(1, audit().count { it.action == "GENERATED" })
    }

    @Test fun billNumbersRunOnAndCancelledBillsKeepTheirs() = runBlocking {
        val first = bills.generate(exampleCart(), PaymentMode.CASH, "2026-12-05")!!
        val second = bills.generate(exampleCart(), PaymentMode.UPI, "2026-12-05")!!
        assertTrue(bills.cancel(second.id))
        val third = bills.generate(exampleCart(), PaymentMode.CASH, "2026-12-06")!!
        assertEquals(listOf(1, 2, 3), listOf(first.number, second.number, third.number))
        assertEquals(listOf(3, 2, 1), bills.observeAllBills().first().map { it.billNumber })
    }

    @Test fun cancellingKeepsTheBillStruckThroughWithAnAuditLine() = runBlocking {
        val saved = bills.generate(exampleCart(), PaymentMode.CASH, "2026-12-05")!!
        assertTrue(bills.cancel(saved.id))
        assertFalse("a bill is cancelled once", bills.cancel(saved.id))
        assertFalse(bills.cancel("no-such-bill"))

        val bill = db.billDao().getBill(saved.id)!!
        assertEquals(BillStatus.CANCELLED, bill.status)
        assertEquals(2, db.billDao().lines(saved.id).size)
        assertEquals(1, audit().count { it.action == "CANCELLED" })
    }

    @Test fun cartsThatCannotBeBilledSaveNothing() = runBlocking {
        assertNull(bills.generate(Cart(), PaymentMode.CASH, "2026-12-05"))
        assertNull(bills.generate(exampleCart().copy(discountPaise = 500_000), PaymentMode.CASH, "2026-12-05"))
        assertNull(bills.generate(exampleCart(BillCustomer.OneOff(" ")), PaymentMode.CASH, "2026-12-05"))
        assertTrue(db.backupDao().bills().isEmpty())
        assertTrue(audit().isEmpty())
    }

    @Test fun customerNamesAreCopiedOntoTheBill() = runBlocking {
        db.registerDao().insertParty(PartyEntity("p1", "Ramesh Kumar", PartyType.CUSTOMER, RegisterBook.MAIN, createdAt = 1, updatedAt = 1))
        // The cart may hold an older spelling of the name: the bill takes the party's name now.
        val forParty = bills.generate(exampleCart(BillCustomer.Party("p1", "Ramesh")), PaymentMode.CASH, "2026-12-05")!!
        val oneOff = bills.generate(exampleCart(BillCustomer.OneOff("  Mohan   Lal ")), PaymentMode.CASH, "2026-12-05")!!
        assertEquals("p1", db.billDao().getBill(forParty.id)!!.partyId)
        assertEquals("Ramesh Kumar", db.billDao().getBill(forParty.id)!!.customerName)
        assertEquals("Mohan Lal", db.billDao().getBill(oneOff.id)!!.customerName)
        assertNull(db.billDao().getBill(oneOff.id)!!.partyId)

        // A party deleted while the cart waited: the bill is not made.
        assertNull(bills.generate(exampleCart(BillCustomer.Party("gone", "Someone")), PaymentMode.CASH, "2026-12-05"))
    }

    @Test fun anItemDeletedWhileInTheCartIsBilledFromItsCopy() = runBlocking {
        val cart = exampleCart()
        catalogue.deleteItem(sugarId)
        val saved = bills.generate(cart, PaymentMode.CASH, "2026-12-05")!!
        val lines = db.billDao().lines(saved.id)
        assertNull(lines[0].itemId)
        assertEquals("Sugar (loose)", lines[0].itemName)
        assertEquals(bagId, lines[1].itemId)
    }

    @Test fun theImageAddressIsKeptWithoutChangingTheBill() = runBlocking {
        val saved = bills.generate(exampleCart(), PaymentMode.CASH, "2026-12-05", now = 1_000)!!
        val before = db.billDao().getBill(saved.id)!!
        bills.setImagePath(saved.id, "content://media/external/images/media/42")
        val after = db.billDao().getBill(saved.id)!!
        assertEquals("content://media/external/images/media/42", after.imagePath)
        assertEquals(before.copy(imagePath = after.imagePath), after)
        // Only the generate line in the audit log: the image is not a change to the bill.
        assertEquals(1, audit().size)
        // The printed copy of the bill comes from the saved rows.
        val doc = after.toDoc(db.billDao().lines(saved.id))
        assertEquals(1, doc.number)
        assertEquals(125_000L, doc.totals.totalPaise)
        assertEquals(listOf("Sugar (loose)", "Rice 25 kg bag"), doc.lines.map { it.itemName })
        assertFalse(doc.cancelled)
    }

    @Test fun changingAnItemsPriceLeavesOldBillsAlone() = runBlocking {
        val saved = bills.generate(exampleCart(), PaymentMode.CASH, "2026-12-05")!!
        catalogue.updateItem(bagId, ItemDraft("Rice 25 kg bag (new)", null, PricingUnit.PACK, "bag", 120_000))
        val lines = db.billDao().lines(saved.id)
        assertEquals("Rice 25 kg bag", lines[1].itemName)
        assertEquals(115_000L, lines[1].ratePaise)
        assertEquals(125_000L, db.billDao().getBill(saved.id)!!.totalPaise)
    }
}
