package com.akshat.staffregister.data.repository

import androidx.room.withTransaction
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.EmployeeEntity
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.data.local.WageRateEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** What a permanent delete would remove, shown to the owner before they confirm. */
data class DeletePreview(val attendanceDays: Int, val payments: Int)

class EmployeeRepository(
    private val db: StaffDatabase,
    private val attendance: AttendanceRepository
) {
    val activeEmployees: Flow<List<EmployeeEntity>> = db.employeeDao().observeActive()

    fun observeInactive(): Flow<List<EmployeeEntity>> = db.employeeDao().observeInactive()
    fun observeById(id: String): Flow<EmployeeEntity?> = db.employeeDao().observeById(id)
    fun observeBalance(id: String): Flow<Long> = db.ledgerDao().observeBalance(id)

    fun observeBalances(): Flow<Map<String, Long>> =
        db.ledgerDao().observeAllBalances().map { rows -> rows.associate { it.employeeId to it.balancePaise } }

    fun observeEmployeeIdsWithWage(): Flow<Set<String>> =
        db.wageRateDao().observeEmployeeIdsWithRates().map { it.toSet() }

    /** The daily wage in force today, or null if none has been set. */
    fun observeCurrentWage(id: String): Flow<Long?> =
        db.wageRateDao().observeRates(id).map { rates ->
            val today = Dates.today()
            rates.firstOrNull { it.effectiveFrom <= today }?.dailyWagePaise
        }

    suspend fun addEmployee(name: String, dailyWagePaise: Long?, notes: String?): String {
        val id = UUID.randomUUID().toString()
        db.withTransaction {
            val now = System.currentTimeMillis()
            db.employeeDao().insert(
                EmployeeEntity(id = id, name = name.trim(), notes = notes?.trim()?.ifEmpty { null },
                    createdAt = now, updatedAt = now)
            )
            if (dailyWagePaise != null) {
                db.wageRateDao().insert(
                    WageRateEntity(UUID.randomUUID().toString(), id, EARLIEST_DATE, dailyWagePaise)
                )
            }
            audit("employee", id, "ADDED", null, name.trim(), now)
        }
        return id
    }

    suspend fun updateDetails(id: String, name: String, notes: String?) {
        db.withTransaction {
            val current = db.employeeDao().getById(id) ?: return@withTransaction
            val now = System.currentTimeMillis()
            db.employeeDao().update(
                current.copy(name = name.trim(), notes = notes?.trim()?.ifEmpty { null }, updatedAt = now)
            )
            audit("employee", id, "EDITED", current.name, name.trim(), now)
        }
    }

    /**
     * Sets a new daily wage. The first rate an employee ever gets applies to all dates; later
     * changes apply from [effectiveFrom] onward and never rewrite earlier finalized days.
     */
    suspend fun changeWage(id: String, newPaise: Long, effectiveFrom: String = Dates.today()) {
        db.withTransaction {
            val hasAny = db.wageRateDao().rateOn(id, "9999-12-31") != null
            val from = if (hasAny) effectiveFrom else EARLIEST_DATE
            db.wageRateDao().insert(WageRateEntity(UUID.randomUUID().toString(), id, from, newPaise))
            attendance.recomputeUnrated(id)
            audit("employee", id, "WAGE_CHANGED", null, "$newPaise paise from $from", System.currentTimeMillis())
        }
    }

    suspend fun setActive(id: String, active: Boolean) {
        db.withTransaction {
            val current = db.employeeDao().getById(id) ?: return@withTransaction
            val now = System.currentTimeMillis()
            db.employeeDao().update(current.copy(isActive = active, updatedAt = now))
            audit("employee", id, if (active) "REACTIVATED" else "DEACTIVATED", null, null, now)
        }
    }

    suspend fun deletePreview(id: String): DeletePreview = DeletePreview(
        attendanceDays = db.backupDao().attendanceCount(id),
        payments = db.backupDao().paymentCount(id)
    )

    /**
     * Permanently removes an INACTIVE employee with all their attendance, wage rates and ledger
     * entries (foreign keys cascade). Keeps one audit line recording who was deleted and their
     * final balance. Refuses to delete an active employee.
     */
    suspend fun deleteEmployee(id: String) {
        db.withTransaction {
            val employee = db.employeeDao().getById(id) ?: return@withTransaction
            check(!employee.isActive) { "Only inactive employees can be deleted" }
            val balance = db.ledgerDao().getBalance(id)
            val days = db.backupDao().attendanceCount(id)
            val payments = db.backupDao().paymentCount(id)
            audit(
                "employee", id, "DELETED", employee.name,
                "final balance ${formatInr(balance)}, $days attendance days, $payments payments",
                System.currentTimeMillis()
            )
            db.employeeDao().deleteById(id)
        }
    }

    private suspend fun audit(type: String, id: String, action: String, before: String?, after: String?, now: Long) {
        db.auditDao().insert(AuditLogEntity(entityType = type, entityId = id, action = action,
            beforeValue = before, afterValue = after, changedAt = now))
    }

    companion object {
        const val EARLIEST_DATE = "2000-01-01"
    }
}
