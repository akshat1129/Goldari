package com.akshat.staffregister.data.backup

import com.akshat.staffregister.data.local.AttendanceEntity
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.EmployeeEntity
import com.akshat.staffregister.data.local.LedgerTransactionEntity
import com.akshat.staffregister.data.local.PartyEntity
import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.data.local.WageRateEntity

/** Everything the app stores, in one object. Balances are not stored: they are derived. */
data class BackupSnapshot(
    val createdAt: Long,
    val employees: List<EmployeeEntity>,
    val wageRates: List<WageRateEntity>,
    val attendance: List<AttendanceEntity>,
    val ledger: List<LedgerTransactionEntity>,
    val audit: List<AuditLogEntity>,
    val parties: List<PartyEntity> = emptyList(),
    val registerEntries: List<RegisterEntryEntity> = emptyList(),
    /** Format of the file this came from. Version 1 files hold attendance data only. */
    val formatVersion: Int = BackupCodec.FORMAT_VERSION
) {
    /** True when the file has no register data at all, so restoring it must leave the register alone. */
    val isAttendanceOnly: Boolean get() = formatVersion < 2
}

data class RestoreSummary(
    val employees: Int,
    val attendanceDays: Int,
    val entries: Int,
    val wageLinkWarnings: Int,
    val parties: Int = 0,
    val registerEntries: Int = 0,
    /** A version 1 file was restored: attendance replaced, register data kept as it was. */
    val attendanceOnly: Boolean = false
)

/** The message is written for the owner and can be shown as is. */
class BackupFormatException(message: String) : Exception(message)
