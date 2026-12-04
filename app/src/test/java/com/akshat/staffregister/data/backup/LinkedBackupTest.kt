package com.akshat.staffregister.data.backup

import com.akshat.staffregister.data.local.PartyEntity
import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.domain.model.RegisterEntryType
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase R2: linked parties and set-off pairs in backup format 2. */
class LinkedBackupTest {
    private fun errors(s: BackupSnapshot) = BackupValidator.structuralErrors(s)

    /** The register sample plus Ramesh, both customer and supplier, linked, with one set-off. */
    private val linked: BackupSnapshot = run {
        val base = sampleSnapshotWithRegister()
        val c = PartyEntity("p3", "Ramesh", PartyType.CUSTOMER, RegisterBook.MAIN, null, null, false, 30L, 31L, linkedPartyId = "p4")
        val s = PartyEntity("p4", "Ramesh", PartyType.SUPPLIER, RegisterBook.MAIN, null, null, false, 32L, 33L, linkedPartyId = "p3")
        val entries = listOf(
            RegisterEntryEntity("re6", "p3", null, "2026-11-05", RegisterEntryType.CREDIT_SALE, 500_000, false, null, 34L, 34L),
            RegisterEntryEntity("re7", "p4", null, "2026-11-05", RegisterEntryType.PURCHASE_ON_CREDIT, 300_000, false, null, 35L, 35L),
            RegisterEntryEntity("re8", "p3", null, "2026-11-06", RegisterEntryType.SET_OFF, -300_000, false, "goods", 36L, 36L, pairedEntryId = "re9"),
            RegisterEntryEntity("re9", "p4", null, "2026-11-06", RegisterEntryType.SET_OFF, -300_000, false, "goods", 36L, 36L, pairedEntryId = "re8")
        )
        base.copy(parties = base.parties + c + s, registerEntries = base.registerEntries + entries)
    }

    private fun withParty(id: String, change: (PartyEntity) -> PartyEntity) =
        linked.copy(parties = linked.parties.map { if (it.id == id) change(it) else it })

    private fun withEntry(id: String, change: (RegisterEntryEntity) -> RegisterEntryEntity) =
        linked.copy(registerEntries = linked.registerEntries.map { if (it.id == id) change(it) else it })

    @Test fun linksAndPairsSurviveARoundTrip() {
        val decoded = BackupCodec.decode(BackupCodec.encode(linked))
        assertEquals(linked, decoded)
        assertTrue(errors(decoded).isEmpty())
    }

    @Test fun aFormat2FileFromBeforeR2ReadsWithNoLinks() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithRegister()))
        val parties = json.getJSONArray("parties")
        for (i in 0 until parties.length()) assertTrue(!parties.getJSONObject(i).has("linkedPartyId"))
        val decoded = BackupCodec.decode(json.toString())
        assertEquals(sampleSnapshotWithRegister(), decoded)
        assertNull(decoded.parties[0].linkedPartyId)
        assertNull(decoded.registerEntries[0].pairedEntryId)
    }

    @Test fun catchesBrokenLinks() {
        assertTrue(errors(withParty("p4") { it.copy(linkedPartyId = null) }).isNotEmpty())          // one way only
        assertTrue(errors(withParty("p3") { it.copy(linkedPartyId = "ghost") }).isNotEmpty())       // missing party
        assertTrue(errors(withParty("p4") { it.copy(type = PartyType.CUSTOMER) }).isNotEmpty())     // two customers
    }

    @Test fun catchesBrokenSetOffPairs() {
        assertTrue(errors(withEntry("re8") { it.copy(pairedEntryId = null) }).isNotEmpty())         // no partner
        assertTrue(errors(withEntry("re8") { it.copy(pairedEntryId = "ghost") }).isNotEmpty())      // missing partner
        assertTrue(errors(withEntry("re9") { it.copy(signedAmountPaise = -100_000) }).isNotEmpty()) // amounts differ
        assertTrue(errors(withEntry("re9") { it.copy(entryDate = "2026-11-07") }).isNotEmpty())     // dates differ
        assertTrue(errors(withEntry("re9") { it.copy(partyId = "p3") }).isNotEmpty())               // both on one party
        assertTrue(errors(withEntry("re8") { it.copy(signedAmountPaise = 300_000) }).isNotEmpty())  // wrong sign
        assertTrue(errors(withEntry("re6") { it.copy(pairedEntryId = "re9") }).isNotEmpty())        // ordinary entry in a pair
    }

    @Test fun aPairStaysValidAfterUnlinking() {
        // Unlinking keeps earlier set-offs in both histories.
        val unlinked = linked.copy(parties = linked.parties.map { it.copy(linkedPartyId = null) })
        assertTrue(errors(unlinked).isEmpty())
    }

    /** Phase R3: a discount let go with a payment points to it (same party, same date). */
    private val withDiscount: BackupSnapshot = linked.copy(
        registerEntries = linked.registerEntries + listOf(
            RegisterEntryEntity("re10", "p3", null, "2026-11-07", RegisterEntryType.PAYMENT_RECEIVED, -190_000, false, null, 37L, 37L),
            RegisterEntryEntity("re11", "p3", null, "2026-11-07", RegisterEntryType.DISCOUNT, -10_000, false, null, 37L, 37L, pairedEntryId = "re10")
        )
    )

    private fun discountWith(change: (RegisterEntryEntity) -> RegisterEntryEntity) =
        withDiscount.copy(registerEntries = withDiscount.registerEntries.map { if (it.id == "re11") change(it) else it })

    @Test fun aDiscountJoinedToItsPaymentRoundTripsAndValidates() {
        assertTrue(errors(withDiscount).isEmpty())
        assertEquals(withDiscount, BackupCodec.decode(BackupCodec.encode(withDiscount)))
        assertTrue(errors(discountWith { it.copy(pairedEntryId = null) }).isEmpty())           // a discount on its own is fine
    }

    @Test fun catchesADiscountThatDoesNotMatchItsPayment() {
        assertTrue(errors(discountWith { it.copy(pairedEntryId = "ghost") }).isNotEmpty())       // missing payment
        assertTrue(errors(discountWith { it.copy(entryDate = "2026-11-08") }).isNotEmpty())      // another date
        assertTrue(errors(discountWith { it.copy(partyId = "p4") }).isNotEmpty())                // another party
        assertTrue(errors(discountWith { it.copy(pairedEntryId = "re6") }).isNotEmpty())         // joined to a sale
    }
}
