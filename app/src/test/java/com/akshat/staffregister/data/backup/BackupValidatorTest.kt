package com.akshat.staffregister.data.backup

import com.akshat.staffregister.domain.model.LedgerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidatorTest {

    @Test fun validSampleHasNoProblems() {
        val s = sampleSnapshot()
        assertTrue(BackupValidator.structuralErrors(s).isEmpty())
        assertTrue(BackupValidator.wageLinkMismatches(s).isEmpty())
    }

    @Test fun catchesAttendanceForAMissingEmployee() {
        val s = sampleSnapshot()
        val bad = s.copy(attendance = s.attendance + s.attendance[0].copy(id = "a9", employeeId = "ghost", workDate = "2026-11-09"))
        assertTrue(BackupValidator.structuralErrors(bad).isNotEmpty())
    }

    @Test fun catchesTwoRecordsForOneEmployeeAndDate() {
        val s = sampleSnapshot()
        val bad = s.copy(attendance = s.attendance + s.attendance[0].copy(id = "a9"))
        assertTrue(BackupValidator.structuralErrors(bad).isNotEmpty())
    }

    @Test fun catchesWageCreditPointingAtMissingAttendance() {
        val s = sampleSnapshot()
        val bad = s.copy(ledger = s.ledger + s.ledger[0].copy(id = "t9", attendanceRecordId = "nope"))
        assertTrue(BackupValidator.structuralErrors(bad).isNotEmpty())
    }

    @Test fun catchesTwoWageCreditsForOneDay() {
        val s = sampleSnapshot()
        val bad = s.copy(ledger = s.ledger + s.ledger[0].copy(id = "t9"))
        assertTrue(BackupValidator.structuralErrors(bad).isNotEmpty())
    }

    @Test fun catchesPaymentWithPositiveAmount() {
        val s = sampleSnapshot()
        val bad = s.copy(ledger = s.ledger.map { if (it.type == LedgerType.WAGE_PAYMENT) it.copy(signedAmountPaise = 30_000) else it })
        assertTrue(BackupValidator.structuralErrors(bad).isNotEmpty())
    }

    @Test fun catchesBadDates() {
        val s = sampleSnapshot()
        val bad = s.copy(attendance = s.attendance.map { if (it.id == "a1") it.copy(workDate = "1 Nov") else it })
        assertTrue(BackupValidator.structuralErrors(bad).isNotEmpty())
    }

    @Test fun flagsWageCreditThatDoesNotMatchAttendance() {
        val s = sampleSnapshot()
        val bad = s.copy(ledger = s.ledger.map { if (it.id == "t2") it.copy(signedAmountPaise = 50_000) else it })
        assertEquals(listOf("a2"), BackupValidator.wageLinkMismatches(bad))
    }

    @Test fun flagsFinalizedDayWithNoCredit() {
        val s = sampleSnapshot()
        val bad = s.copy(ledger = s.ledger.filter { it.id != "t1" })
        assertEquals(listOf("a1"), BackupValidator.wageLinkMismatches(bad))
    }

    @Test fun flagsIncompleteDayThatHasACredit() {
        val s = sampleSnapshot()
        val extra = s.ledger[0].copy(id = "t9", attendanceRecordId = "a3")
        assertEquals(listOf("a3"), BackupValidator.wageLinkMismatches(s.copy(ledger = s.ledger + extra)))
    }
}
