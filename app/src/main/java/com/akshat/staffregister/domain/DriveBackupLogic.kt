package com.akshat.staffregister.domain

/** A backup file in the app's own area of Google Drive. [createdAt] in epoch milliseconds. */
data class DriveFile(val id: String, val name: String, val createdAt: Long)

/** What Settings says about the Drive backup (scope 12.1). */
enum class DriveState { OFF, UP_TO_DATE, WAITING, FAILED, NEEDS_SIGN_IN }

/**
 * Rules for the automatic Google Drive backup (scope 12.1). Pure, so they are unit tested.
 * One file per day is kept (the newest of that day), and the last [KEEP_DAYS] days are kept.
 */
object DriveBackupLogic {
    const val KEEP_DAYS = 14
    private const val PREFIX = "staff-register-backup-"
    private val NAME = Regex("""staff-register-backup-(\d{4}-\d{2}-\d{2})(?:-\d+)?\.json""")

    /** e.g. "staff-register-backup-2026-12-05-1764930000000.json": the day, then the moment, so names never clash. */
    fun fileName(date: String, nowMillis: Long): String = "$PREFIX$date-$nowMillis.json"

    /** The day a backup file belongs to, or null for a file that is not one of ours. */
    fun dateOf(name: String): String? = NAME.matchEntire(name)?.groupValues?.get(1)

    /**
     * Files to delete after an upload: older copies from the same day, and every day beyond the
     * newest [keepDays]. Files that are not backups are never touched.
     */
    fun toDelete(files: List<DriveFile>, keepDays: Int = KEEP_DAYS): List<DriveFile> {
        val ours = files.filter { dateOf(it.name) != null }
        val byDay = ours.groupBy { dateOf(it.name)!! }
        val keptDays = byDay.keys.sortedDescending().take(keepDays).toSet()
        return ours.filter { f ->
            val day = dateOf(f.name)!!
            val newestOfDay = byDay.getValue(day).maxWith(compareBy<DriveFile> { it.createdAt }.thenBy { it.name })
            day !in keptDays || f != newestOfDay
        }
    }

    /** The backups to offer for restore: one per day, newest first. */
    fun restoreChoices(files: List<DriveFile>): List<DriveFile> {
        val keep = files.filter { dateOf(it.name) != null }.toSet() - toDelete(files, Int.MAX_VALUE).toSet()
        return keep.sortedWith(compareByDescending<DriveFile> { dateOf(it.name) }.thenByDescending { it.createdAt })
    }

    /**
     * Why a backup must not be uploaded, or null when it may. A backup that fails validation, or
     * is suddenly empty while the last uploaded one was not, could replace a good copy.
     */
    fun refuseReason(validationErrors: List<String>, rows: Int, lastUploadedRows: Int): String? = when {
        validationErrors.isNotEmpty() -> "The data did not pass the safety check (${validationErrors.first()})"
        rows == 0 && lastUploadedRows > 0 -> "The data is suddenly empty while the last backup was not"
        else -> null
    }
}
