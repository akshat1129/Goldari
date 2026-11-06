package com.akshat.staffregister.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.akshat.staffregister.domain.model.AttendanceStatus
import com.akshat.staffregister.domain.model.LedgerType

@Entity(tableName = "employees")
data class EmployeeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isActive: Boolean = true,
    val notes: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * Effective-dated daily wage. The rate for a date is the row with the latest
 * effectiveFrom <= that date. No row = "wage setup incomplete".
 */
@Entity(
    tableName = "wage_rates",
    foreignKeys = [ForeignKey(
        entity = EmployeeEntity::class,
        parentColumns = ["id"], childColumns = ["employeeId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["employeeId", "effectiveFrom"], unique = true)]
)
data class WageRateEntity(
    @PrimaryKey val id: String,
    val employeeId: String,
    val effectiveFrom: String,      // YYYY-MM-DD
    val dailyWagePaise: Long
)

@Entity(
    tableName = "attendance",
    foreignKeys = [ForeignKey(
        entity = EmployeeEntity::class,
        parentColumns = ["id"], childColumns = ["employeeId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["employeeId", "workDate"], unique = true)]
)
data class AttendanceEntity(
    @PrimaryKey val id: String,
    val employeeId: String,
    val workDate: String,                       // YYYY-MM-DD
    val firstHalf: AttendanceStatus? = null,    // null = Unmarked
    val secondHalf: AttendanceStatus? = null,   // null = Unmarked
    val appliedDailyWagePaise: Long? = null,    // rate snapshot used for this day's wage
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "ledger_transactions",
    foreignKeys = [
        ForeignKey(
            entity = EmployeeEntity::class,
            parentColumns = ["id"], childColumns = ["employeeId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AttendanceEntity::class,
            parentColumns = ["id"], childColumns = ["attendanceRecordId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["employeeId", "transactionDate"]),
        // One wage credit per attendance record (NULLs, i.e. manual payments, are allowed many times).
        Index(value = ["attendanceRecordId"], unique = true)
    ]
)
data class LedgerTransactionEntity(
    @PrimaryKey val id: String,
    val employeeId: String,
    val transactionDate: String,        // YYYY-MM-DD
    val type: LedgerType,
    val signedAmountPaise: Long,        // + wage earned, - payment/advance
    val note: String? = null,
    val attendanceRecordId: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "audit_log")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String,
    val entityId: String,
    val action: String,
    val beforeValue: String? = null,
    val afterValue: String? = null,
    val changedAt: Long
)
