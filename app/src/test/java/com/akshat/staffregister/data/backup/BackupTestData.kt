package com.akshat.staffregister.data.backup

import com.akshat.staffregister.data.local.AttendanceEntity
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.EmployeeEntity
import com.akshat.staffregister.data.local.LedgerTransactionEntity
import com.akshat.staffregister.data.local.WageRateEntity
import com.akshat.staffregister.domain.model.AttendanceStatus
import com.akshat.staffregister.domain.model.LedgerType

/** One employee with a full day (credit), a half day (credit), an unmarked day and a payment. */
fun sampleSnapshot(): BackupSnapshot {
    val emp = EmployeeEntity("e1", "Ravi", true, "driver", 1L, 2L)
    val rate = WageRateEntity("r1", "e1", "2000-01-01", 50_000)
    val a1 = AttendanceEntity("a1", "e1", "2026-11-01", AttendanceStatus.PRESENT, AttendanceStatus.PRESENT, 50_000, 3L, 4L)
    val a2 = AttendanceEntity("a2", "e1", "2026-11-02", AttendanceStatus.PRESENT, AttendanceStatus.ABSENT, 50_000, 3L, 4L)
    val a3 = AttendanceEntity("a3", "e1", "2026-11-03", AttendanceStatus.PRESENT, null, 50_000, 3L, 4L)
    val c1 = LedgerTransactionEntity("t1", "e1", "2026-11-01", LedgerType.WAGE_EARNED, 50_000, null, "a1", 5L, 6L)
    val c2 = LedgerTransactionEntity("t2", "e1", "2026-11-02", LedgerType.WAGE_EARNED, 25_000, null, "a2", 5L, 6L)
    val pay = LedgerTransactionEntity("t3", "e1", "2026-11-05", LedgerType.WAGE_PAYMENT, -30_000, "part payment", null, 7L, 8L)
    val log = AuditLogEntity(1, "attendance", "a1", "SET_FIRST", "UNMARKED", "PRESENT", 9L)
    return BackupSnapshot(100L, listOf(emp), listOf(rate), listOf(a1, a2, a3), listOf(c1, c2, pay), listOf(log))
}
