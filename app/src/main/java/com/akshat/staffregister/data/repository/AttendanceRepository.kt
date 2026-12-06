package com.akshat.staffregister.data.repository

import androidx.room.withTransaction
import com.akshat.staffregister.data.local.AttendanceEntity
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.LedgerTransactionEntity
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.domain.AttendanceCycle
import com.akshat.staffregister.domain.WageCalculator
import com.akshat.staffregister.domain.WageCreditAction
import com.akshat.staffregister.domain.WageCreditPlanner
import com.akshat.staffregister.domain.model.AttendanceStatus
import com.akshat.staffregister.domain.model.Half
import com.akshat.staffregister.domain.model.LedgerType
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class AttendanceRepository(private val db: StaffDatabase) {

    fun observeForDate(workDate: String): Flow<List<AttendanceEntity>> =
        db.attendanceDao().observeForDate(workDate)

    /**
     * One tap on a half: Not marked -> Present -> Absent -> Not marked. The current value is read
     * from the database inside the transaction, so quick repeated taps can never use a stale value.
     */
    suspend fun cycleStatus(employeeId: String, workDate: String, half: Half) {
        db.withTransaction {
            val existing = db.attendanceDao().find(employeeId, workDate)
            val old = when (half) {
                Half.FIRST -> existing?.firstHalf
                Half.SECOND -> existing?.secondHalf
            }
            setStatus(employeeId, workDate, half, AttendanceCycle.next(old))
        }
    }

    /**
     * "All present" (Phase U1): marks Present every half of these employees that is not marked yet
     * on this date. Halves already marked (Present or Absent) are left as they are. All in one
     * transaction; returns the halves that changed so the screen can offer Undo.
     */
    suspend fun markUnmarkedPresent(employeeIds: List<String>, workDate: String): List<Pair<String, Half>> =
        db.withTransaction {
            val changed = mutableListOf<Pair<String, Half>>()
            for (id in employeeIds) {
                val existing = db.attendanceDao().find(id, workDate)
                for (half in Half.entries) {
                    val old = when (half) {
                        Half.FIRST -> existing?.firstHalf
                        Half.SECOND -> existing?.secondHalf
                    }
                    if (old == null) {
                        setStatus(id, workDate, half, AttendanceStatus.PRESENT)
                        changed += id to half
                    }
                }
            }
            changed
        }

    /** Undo of [markUnmarkedPresent]: clears exactly the halves it marked. */
    suspend fun clearHalves(halves: List<Pair<String, Half>>, workDate: String) {
        db.withTransaction {
            for ((id, half) in halves) setStatus(id, workDate, half, null)
        }
    }

    /**
     * Sets (or clears, with null) one half for one employee on one date.
     * Attendance and its linked wage credit change together in one database transaction.
     */
    suspend fun setStatus(employeeId: String, workDate: String, half: Half, status: AttendanceStatus?) {
        db.withTransaction {
            val dao = db.attendanceDao()
            val now = System.currentTimeMillis()
            val existing = dao.find(employeeId, workDate)
            val oldStatus = when (half) {
                Half.FIRST -> existing?.firstHalf
                Half.SECOND -> existing?.secondHalf
            }
            if (existing == null && status == null) return@withTransaction
            if (existing != null && oldStatus == status) return@withTransaction

            val base = existing ?: AttendanceEntity(
                id = UUID.randomUUID().toString(),
                employeeId = employeeId,
                workDate = workDate,
                createdAt = now,
                updatedAt = now
            )
            val changed = when (half) {
                Half.FIRST -> base.copy(firstHalf = status, updatedAt = now)
                Half.SECOND -> base.copy(secondHalf = status, updatedAt = now)
            }
            syncWage(changed, now)

            db.auditDao().insert(
                AuditLogEntity(
                    entityType = "attendance",
                    entityId = changed.id,
                    action = "SET_${half.name}",
                    beforeValue = "employee=$employeeId date=$workDate ${oldStatus?.name ?: "UNMARKED"}",
                    afterValue = "employee=$employeeId date=$workDate ${status?.name ?: "UNMARKED"}",
                    changedAt = now
                )
            )
        }
    }

    /** After an employee's first wage rate is set, finalize days that were saved without a rate. */
    suspend fun recomputeUnrated(employeeId: String) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            db.attendanceDao().findWithoutRate(employeeId).forEach { syncWage(it, now) }
        }
    }

    /**
     * Saves the attendance row (with the wage rate applicable on its date) and makes the linked
     * wage-credit ledger entry match: insert, update or delete. Safe to call repeatedly.
     */
    private suspend fun syncWage(record: AttendanceEntity, now: Long) {
        val rate = db.wageRateDao().rateOn(record.employeeId, record.workDate)?.dailyWagePaise
        val synced = if (record.appliedDailyWagePaise != rate) {
            record.copy(appliedDailyWagePaise = rate, updatedAt = now)
        } else record
        db.attendanceDao().upsert(synced) // must exist before the ledger row that references it

        val earned = rate?.let { WageCalculator.earnedPaise(it, synced.firstHalf, synced.secondHalf) }
        val ledger = db.ledgerDao()
        val credit = ledger.getByAttendanceId(synced.id)
        when (val action = WageCreditPlanner.plan(credit?.signedAmountPaise, earned)) {
            WageCreditAction.None -> Unit
            is WageCreditAction.Insert -> ledger.insert(
                LedgerTransactionEntity(
                    id = UUID.randomUUID().toString(),
                    employeeId = synced.employeeId,
                    transactionDate = synced.workDate,
                    type = LedgerType.WAGE_EARNED,
                    signedAmountPaise = action.amountPaise,
                    attendanceRecordId = synced.id,
                    createdAt = now,
                    updatedAt = now
                )
            )
            is WageCreditAction.Update -> credit?.let {
                ledger.update(it.copy(signedAmountPaise = action.amountPaise, updatedAt = now))
            }
            WageCreditAction.Delete -> credit?.let { ledger.deleteById(it.id) }
        }
    }
}
