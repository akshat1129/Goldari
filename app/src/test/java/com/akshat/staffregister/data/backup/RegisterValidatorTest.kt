package com.akshat.staffregister.data.backup

import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.domain.model.RegisterEntryType
import org.junit.Assert.assertTrue
import org.junit.Test

/** The validator's checks on register tables, run before a backup touches the phone. */
class RegisterValidatorTest {
    private val s = sampleSnapshotWithRegister()
    private fun errors(snapshot: BackupSnapshot) = BackupValidator.structuralErrors(snapshot)

    /** The sample plus one extra entry made by changing a copy of the credit sale. */
    private fun withEntry(change: (RegisterEntryEntity) -> RegisterEntryEntity) =
        s.copy(registerEntries = s.registerEntries + change(s.registerEntries[1]).copy(id = "re9"))

    @Test fun validRegisterSampleHasNoProblems() {
        assertTrue(errors(s).isEmpty())
    }

    @Test fun catchesDuplicatePartyIds() {
        assertTrue(errors(s.copy(parties = s.parties + s.parties[0].copy(name = "Other"))).isNotEmpty())
    }

    @Test fun catchesBlankPartyName() {
        assertTrue(errors(s.copy(parties = listOf(s.parties[0].copy(name = " "), s.parties[1]))).isNotEmpty())
    }

    @Test fun catchesDuplicateEntryIds() {
        assertTrue(errors(s.copy(registerEntries = s.registerEntries + s.registerEntries[0])).isNotEmpty())
    }

    @Test fun catchesEntryForMissingParty() {
        assertTrue(errors(withEntry { it.copy(partyId = "ghost") }).isNotEmpty())
    }

    @Test fun catchesEntryWithBothPartyAndOneOffName() {
        assertTrue(errors(withEntry { it.copy(oneOffName = "Walk-in", settledToday = true) }).isNotEmpty())
    }

    @Test fun catchesEntryWithNeitherPartyNorName() {
        assertTrue(errors(withEntry { it.copy(partyId = null, oneOffName = null, settledToday = true) }).isNotEmpty())
    }

    @Test fun catchesUnsettledOneOffEntry() {
        assertTrue(errors(withEntry { it.copy(partyId = null, oneOffName = "Walk-in", settledToday = false) }).isNotEmpty())
    }

    @Test fun catchesSettledTodayOnAPayment() {
        val bad = withEntry {
            it.copy(type = RegisterEntryType.PAYMENT_RECEIVED, signedAmountPaise = -100, settledToday = true)
        }
        assertTrue(errors(bad).isNotEmpty())
    }

    @Test fun catchesBadEntryDate() {
        assertTrue(errors(withEntry { it.copy(entryDate = "4/11/2026") }).isNotEmpty())
    }

    @Test fun catchesZeroAmount() {
        assertTrue(errors(withEntry { it.copy(signedAmountPaise = 0) }).isNotEmpty())
    }

    @Test fun catchesSaleWithNegativeAmount() {
        assertTrue(errors(withEntry { it.copy(signedAmountPaise = -100) }).isNotEmpty())
    }

    @Test fun catchesPaymentOrDiscountWithPositiveAmount() {
        assertTrue(errors(withEntry { it.copy(type = RegisterEntryType.PAYMENT_MADE, signedAmountPaise = 100) }).isNotEmpty())
        assertTrue(errors(withEntry { it.copy(type = RegisterEntryType.DISCOUNT, signedAmountPaise = 100) }).isNotEmpty())
    }

    @Test fun openingBalanceMayBeEitherSign() {
        assertTrue(errors(withEntry { it.copy(type = RegisterEntryType.OPENING_BALANCE, signedAmountPaise = 500) }).isEmpty())
        assertTrue(errors(withEntry { it.copy(type = RegisterEntryType.OPENING_BALANCE, signedAmountPaise = -500) }).isEmpty())
    }
}
