package com.akshat.staffregister.ui.register

import com.akshat.staffregister.domain.model.PartyType
import org.junit.Assert.assertEquals
import org.junit.Test

/** The plain sentences the owner reads about a balance. */
class RegisterLabelsTest {
    @Test fun customerSentences() {
        assertEquals("Sharma owes the shop ₹22,000", balanceSentence("Sharma", PartyType.CUSTOMER, 2_200_000))
        assertEquals("Sharma will owe the shop ₹22,000", balanceSentence("Sharma", PartyType.CUSTOMER, 2_200_000, future = true))
        assertEquals("Sharma has an advance of ₹3,000", balanceSentence("Sharma", PartyType.CUSTOMER, -300_000))
    }

    @Test fun supplierSentences() {
        assertEquals("The shop owes Gupta ₹4,500", balanceSentence("Gupta", PartyType.SUPPLIER, 450_000))
        assertEquals("Gupta will have an advance of ₹500", balanceSentence("Gupta", PartyType.SUPPLIER, -50_000, future = true))
    }

    @Test fun settledSentences() {
        assertEquals("Ravi is fully settled", balanceSentence("Ravi", PartyType.CUSTOMER, 0))
        assertEquals("Ravi will be fully settled", balanceSentence("Ravi", PartyType.SUPPLIER, 0, future = true))
    }

    @Test fun openingDirectionWordsFitTheType() {
        assertEquals("They owe the shop" to "Paid in advance", openingDirectionLabels(PartyType.CUSTOMER))
        assertEquals("Shop owes them" to "Paid in advance", openingDirectionLabels(PartyType.SUPPLIER))
    }

    @Test fun entryCountsReadNaturally() {
        assertEquals("no entries", entriesPhrase(0))
        assertEquals("their 1 entry", entriesPhrase(1))
        assertEquals("all 3 of their entries", entriesPhrase(3))
    }
}
