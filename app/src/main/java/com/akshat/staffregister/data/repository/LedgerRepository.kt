package com.akshat.staffregister.data.repository

import androidx.room.withTransaction
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.data.local.AttendanceEntity
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.LedgerTransactionEntity
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.domain.model.LedgerType
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Manual money entries (wage payments and advances). Wage credits are owned by attendance and
 * can only change by correcting attendance, never here. Each change returns what an Undo needs.
 */
class LedgerRepository(private val db: StaffDatabase) {

    fun observeEntries(employeeId: String): Flow<List<LedgerTransactionEntity>> =
        db.ledgerDao().observeForEmployee(employeeId)

    fun observeAttendanceInRange(employeeId: String, startInclusive: String, endExclusive: String): Flow<List<AttendanceEntity>> =
        db.attendanceDao().observeForRange(employeeId, startInclusive, endExclusive)

    /** Returns the new entry's id (so it can be undone), or null if the input was invalid. */
    suspend fun addTransaction(employeeId: String, type: LedgerType, date: String, amountPaise: Long, note: String?): String? {
        if (!isPayout(type) || amountPaise <= 0) return null
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val tx = LedgerTransactionEntity(
                id = UUID.randomUUID().toString(),
                employeeId = employeeId,
                transactionDate = date,
                type = type,
                signedAmountPaise = -amountPaise,
                note = note?.trim()?.ifEmpty { null },
                createdAt = now,
                updatedAt = now
            )
            db.ledgerDao().insert(tx)
            audit(tx.id, "ADDED", null, describe(tx), now)
            tx.id
        }
    }

    /** Returns the entry as it was before the change (so it can be undone), or null if nothing changed. */
    suspend fun updateTransaction(id: String, type: LedgerType, date: String, amountPaise: Long, note: String?): LedgerTransactionEntity? {
        if (!isPayout(type) || amountPaise <= 0) return null
        return db.withTransaction<LedgerTransactionEntity?> {
            val old = db.ledgerDao().getById(id) ?: return@withTransaction null
            if (old.attendanceRecordId != null) return@withTransaction null // wage credits are not editable
            val now = System.currentTimeMillis()
            val updated = old.copy(
                type = type,
                transactionDate = date,
                signedAmountPaise = -amountPaise,
                note = note?.trim()?.ifEmpty { null },
                updatedAt = now
            )
            db.ledgerDao().update(updated)
            audit(id, "EDITED", describe(old), describe(updated), now)
            old
        }
    }

    /** Returns the deleted entry (so it can be restored), or null if nothing was deleted. */
    suspend fun deleteTransaction(id: String): LedgerTransactionEntity? =
        db.withTransaction<LedgerTransactionEntity?> {
            val old = db.ledgerDao().getById(id) ?: return@withTransaction null
            if (old.attendanceRecordId != null) return@withTransaction null
            db.ledgerDao().deleteById(id)
            audit(id, "DELETED", describe(old), null, System.currentTimeMillis())
            old
        }

    /** Undo of a delete: puts the exact entry back, unless it exists already or its employee is gone. */
    suspend fun restoreTransaction(tx: LedgerTransactionEntity) {
        if (tx.attendanceRecordId != null) return
        db.withTransaction {
            if (db.ledgerDao().getById(tx.id) != null) return@withTransaction
            if (db.employeeDao().getById(tx.employeeId) == null) return@withTransaction
            val now = System.currentTimeMillis()
            db.ledgerDao().insert(tx.copy(updatedAt = now))
            audit(tx.id, "RESTORED", null, describe(tx), now)
        }
    }

    private fun isPayout(type: LedgerType) = type == LedgerType.WAGE_PAYMENT || type == LedgerType.ADVANCE

    private fun describe(tx: LedgerTransactionEntity): String =
        "${tx.type.name} ${tx.transactionDate} ${formatInr(-tx.signedAmountPaise)}" +
            (tx.note?.let { " note=$it" } ?: "") + " employee=${tx.employeeId}"

    private suspend fun audit(id: String, action: String, before: String?, after: String?, now: Long) {
        db.auditDao().insert(
            AuditLogEntity(entityType = "ledger_transaction", entityId = id, action = action,
                beforeValue = before, afterValue = after, changedAt = now)
        )
    }
}
