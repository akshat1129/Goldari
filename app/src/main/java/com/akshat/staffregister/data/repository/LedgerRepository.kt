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
 * can only change by correcting attendance, never here.
 */
class LedgerRepository(private val db: StaffDatabase) {

    fun observeEntries(employeeId: String): Flow<List<LedgerTransactionEntity>> =
        db.ledgerDao().observeForEmployee(employeeId)

    fun observeAttendanceInRange(employeeId: String, startInclusive: String, endExclusive: String): Flow<List<AttendanceEntity>> =
        db.attendanceDao().observeForRange(employeeId, startInclusive, endExclusive)

    suspend fun addTransaction(employeeId: String, type: LedgerType, date: String, amountPaise: Long, note: String?) {
        if (!isPayout(type) || amountPaise <= 0) return
        db.withTransaction {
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
        }
    }

    suspend fun updateTransaction(id: String, type: LedgerType, date: String, amountPaise: Long, note: String?) {
        if (!isPayout(type) || amountPaise <= 0) return
        db.withTransaction {
            val old = db.ledgerDao().getById(id) ?: return@withTransaction
            if (old.attendanceRecordId != null) return@withTransaction // wage credits are not editable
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
        }
    }

    suspend fun deleteTransaction(id: String) {
        db.withTransaction {
            val old = db.ledgerDao().getById(id) ?: return@withTransaction
            if (old.attendanceRecordId != null) return@withTransaction
            db.ledgerDao().deleteById(id)
            audit(id, "DELETED", describe(old), null, System.currentTimeMillis())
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
