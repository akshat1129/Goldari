package com.akshat.staffregister.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.akshat.staffregister.domain.model.AttendanceStatus
import com.akshat.staffregister.domain.model.LedgerType
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.PricingUnit
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.domain.model.RegisterEntryType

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

// ----- Register lateral (database version 2; links added in version 3) -----

/** A customer or supplier, kept in the main register or the local register. */
@Entity(tableName = "parties", indices = [Index(value = ["book"])])
data class PartyEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: PartyType,
    val book: RegisterBook,
    val phone: String? = null,
    val note: String? = null,
    val isArchived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    /** The same person's party of the other type (database version 3, owner decision 20). */
    val linkedPartyId: String? = null
)

/**
 * One line of the daily page. Exactly one of [partyId] or [oneOffName] is set; a one-off name is
 * only allowed when the entry is [settledToday]. Settled-today entries do not change any balance.
 */
@Entity(
    tableName = "register_entries",
    foreignKeys = [ForeignKey(
        entity = PartyEntity::class,
        parentColumns = ["id"], childColumns = ["partyId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [
        Index(value = ["partyId", "entryDate"]),
        Index(value = ["entryDate"])
    ]
)
data class RegisterEntryEntity(
    @PrimaryKey val id: String,
    val partyId: String? = null,
    val oneOffName: String? = null,
    val entryDate: String,              // YYYY-MM-DD
    val type: RegisterEntryType,
    val signedAmountPaise: Long,        // sign follows the type; see RegisterEntryType
    val settledToday: Boolean = false,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    /** For a set-off: the matching entry on the linked party's side (database version 3). */
    val pairedEntryId: String? = null
)

// ----- Billing lateral: the item catalogue (database version 4) -----

/** An owner-made category of items (Grains, Oil, Spices …). Lower sortOrder comes first. */
@Entity(tableName = "item_categories")
data class ItemCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sortOrder: Int
)

/**
 * One line of the price list. The price is for one [pricingUnit] (a pack carries a [packLabel]
 * such as bag or tin). There is no stock quantity: this is a price list, not a stock register.
 * Deleting a category leaves its items without one.
 */
@Entity(
    tableName = "items",
    foreignKeys = [ForeignKey(
        entity = ItemCategoryEntity::class,
        parentColumns = ["id"], childColumns = ["categoryId"],
        onDelete = ForeignKey.SET_NULL
    )],
    indices = [Index(value = ["categoryId"])]
)
data class ItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val categoryId: String? = null,
    val pricingUnit: PricingUnit,
    val packLabel: String? = null,
    val pricePaise: Long,
    val isArchived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)
