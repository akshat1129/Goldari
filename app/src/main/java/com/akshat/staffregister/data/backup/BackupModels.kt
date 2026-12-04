package com.akshat.staffregister.data.backup

import com.akshat.staffregister.data.local.AttendanceEntity
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.EmployeeEntity
import com.akshat.staffregister.data.local.LedgerTransactionEntity
import com.akshat.staffregister.data.local.WageRateEntity

/** Everything the app stores, in one object. Balances are not stored: they are derived. */
data class BackupSnapshot(
    val createdAt: Long,
    val employees: List<EmployeeEntity>,
    val wageRates: List<WageRateEntity>,
    val attendance: List<AttendanceEntity>,
    val ledger: List<LedgerTransactionEntity>,
    val audit: List<AuditLogEntity>
)

data class RestoreSummary(
    val employees: Int,
    val attendanceDays: Int,
    val entries: Int,
    val wageLinkWarnings: Int
)

/** The message is written for the owner and can be shown as is. */
class BackupFormatException(message: String) : Exception(message)
