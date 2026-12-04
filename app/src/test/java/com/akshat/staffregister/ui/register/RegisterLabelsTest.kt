package com.akshat.staffregister.ui.register

import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.RegisterBook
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

    @Test fun linkedCardWords() {
        assertEquals("Ramesh owes the shop ₹5,000", customerSideSentence("Ramesh", 500_000))
        assertEquals("Ramesh has paid ₹200 in advance", customerSideSentence("Ramesh", -20_000))
        assertEquals("Nothing due on the customer side", customerSideSentence("Ramesh", 0))
        assertEquals("The shop owes Ramesh ₹3,000", supplierSideSentence("Ramesh", 300_000))
        assertEquals("The shop has paid Ramesh ₹100 in advance", supplierSideSentence("Ramesh", -10_000))
        assertEquals("Overall ₹2,000 to receive", overallSentence(200_000))
        assertEquals("Overall ₹2,000 to pay", overallSentence(-200_000))
        assertEquals("Overall settled", overallSentence(0))
    }

    @Test fun dailyPageTags() {
        assertEquals("Settled", dailyTag(true, RegisterBook.LOCAL))
        assertEquals("Settled", dailyTag(true, null))
        assertEquals("Register", dailyTag(false, RegisterBook.MAIN))
        assertEquals("Local", dailyTag(false, RegisterBook.LOCAL))
    }
}
