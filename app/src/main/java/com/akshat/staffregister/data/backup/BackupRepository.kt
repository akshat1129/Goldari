package com.akshat.staffregister.data.backup

import androidx.room.withTransaction
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.StaffDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class BackupRepository(
    private val db: StaffDatabase,
    private val settings: BackupSettings,
    private val safetyDir: File
) {
    private val safetyFile get() = File(safetyDir, "safety-copy.json")

    /** Reads every table in one consistent transaction. */
    suspend fun createSnapshot(): BackupSnapshot = db.withTransaction {
        val dao = db.backupDao()
        BackupSnapshot(
            createdAt = System.currentTimeMillis(),
            employees = dao.employees(),
            wageRates = dao.wageRates(),
            attendance = dao.attendance(),
            ledger = dao.ledger(),
            audit = dao.audit()
        )
    }

    /** Writes a dated backup file into [dir] and records the time. Returns the file. */
    suspend fun exportToFile(dir: File): File {
        val file = File(dir, "staff-register-backup-${Dates.today()}.json")
        writeSnapshotTo(file)
        settings.markBackup(System.currentTimeMillis())
        return file
    }

    private suspend fun writeSnapshotTo(file: File) {
        val text = BackupCodec.encode(createSnapshot())
        withContext(Dispatchers.IO) {
            file.parentFile?.mkdirs()
            file.writeText(text)
        }
    }

    /**
     * Saves the current data inside the app's private storage. Done automatically just before a
     * restore or a permanent delete, so "Undo" can bring the data back. Only the latest copy is kept.
     */
    suspend fun saveSafetyCopy() {
        writeSnapshotTo(safetyFile)
        settings.markSafetyCopy(System.currentTimeMillis())
    }

    suspend fun readSafetyCopy(): String = withContext(Dispatchers.IO) { safetyFile.readText() }

    /** Reads and fully validates a backup file's text without changing anything. */
    @Throws(BackupFormatException::class)
    suspend fun parseAndValidate(text: String): BackupSnapshot = withContext(Dispatchers.Default) {
        val snapshot = BackupCodec.decode(text)
        val errors = BackupValidator.structuralErrors(snapshot)
        if (errors.isNotEmpty()) {
            throw BackupFormatException("The backup contains inconsistent data (${errors.first()}), so it was not used.")
        }
        snapshot
    }

    /**
     * Replaces all data on this phone with the snapshot, all or nothing. A copy of the current
     * data is saved first. If anything fails, the transaction rolls back and nothing changes.
     */
    suspend fun restore(snapshot: BackupSnapshot): RestoreSummary {
        runCatching { saveSafetyCopy() }
        val warnings = BackupValidator.wageLinkMismatches(snapshot)
        db.withTransaction {
            val dao = db.backupDao()
            dao.clearAudit()
            dao.clearLedger()
            dao.clearAttendance()
            dao.clearWageRates()
            dao.clearEmployees()
            dao.insertEmployees(snapshot.employees)
            dao.insertWageRates(snapshot.wageRates)
            dao.insertAttendance(snapshot.attendance)
            dao.insertLedger(snapshot.ledger)
            dao.insertAudit(snapshot.audit)
            db.auditDao().insert(
                AuditLogEntity(
                    entityType = "backup", entityId = "restore", action = "RESTORED",
                    afterValue = "backup created ${snapshot.createdAt}: ${snapshot.employees.size} employees, " +
                        "${snapshot.attendance.size} attendance days, ${snapshot.ledger.size} ledger entries",
                    changedAt = System.currentTimeMillis()
                )
            )
        }
        return RestoreSummary(
            employees = snapshot.employees.size,
            attendanceDays = snapshot.attendance.size,
            entries = snapshot.ledger.count { it.attendanceRecordId == null },
            wageLinkWarnings = warnings.size
        )
    }
}
