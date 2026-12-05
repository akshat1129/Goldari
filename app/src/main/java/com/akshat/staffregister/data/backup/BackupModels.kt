package com.akshat.staffregister.data.backup

import com.akshat.staffregister.data.local.AttendanceEntity
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.BillEntity
import com.akshat.staffregister.data.local.BillLineEntity
import com.akshat.staffregister.data.local.EmployeeEntity
import com.akshat.staffregister.data.local.ItemCategoryEntity
import com.akshat.staffregister.data.local.ItemEntity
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
    val itemCategories: List<ItemCategoryEntity> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val bills: List<BillEntity> = emptyList(),
    val billLines: List<BillLineEntity> = emptyList(),
    /** Format of the file this came from. Version 1 files hold attendance data only; version 2 adds the register. */
    val formatVersion: Int = BackupCodec.FORMAT_VERSION
) {
    /** True when the file has no register data at all, so restoring it must leave the register alone. */
    val isAttendanceOnly: Boolean get() = formatVersion < 2

    /** False for files made before the item list existed (formats 1 and 2): restoring them leaves it alone. */
    val hasCatalogue: Boolean get() = formatVersion >= 3

    /** False for files made before bills existed (formats 1 to 3): restoring them leaves the phone's bills alone. */
    val hasBills: Boolean get() = formatVersion >= 4
}

data class RestoreSummary(
    val employees: Int,
    val attendanceDays: Int,
    val entries: Int,
    val wageLinkWarnings: Int,
    val parties: Int = 0,
    val registerEntries: Int = 0,
    /** A version 1 file was restored: attendance replaced, register data kept as it was. */
    val attendanceOnly: Boolean = false,
    val items: Int = 0,
    /** A file older than format 3 was restored: the item list on the phone was kept as it was. */
    val catalogueKept: Boolean = false,
    val bills: Int = 0,
    /** A file older than format 4 was restored: the bills on the phone were kept as they were. */
    val billsKept: Boolean = false
)

/** The message is written for the owner and can be shown as is. */
class BackupFormatException(message: String) : Exception(message)
