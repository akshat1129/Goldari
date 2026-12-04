package com.akshat.staffregister.data.backup

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Remembers when a backup file was last created and when the automatic safety copy was last saved (0 = never). */
class BackupSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("backup", Context.MODE_PRIVATE)

    private val _lastBackupAt = MutableStateFlow(prefs.getLong("last_backup_at", 0L))
    val lastBackupAt: StateFlow<Long> = _lastBackupAt.asStateFlow()

    private val _safetyCopyAt = MutableStateFlow(prefs.getLong("safety_copy_at", 0L))
    val safetyCopyAt: StateFlow<Long> = _safetyCopyAt.asStateFlow()

    /** The moment this feature first ran: the starting point for the "no backup for a week" reminder. */
    val baselineAt: Long = prefs.getLong("baseline_at", 0L).let { saved ->
        if (saved > 0) saved
        else System.currentTimeMillis().also { now -> prefs.edit().putLong("baseline_at", now).commit() }
    }

    fun markBackup(timeMillis: Long) {
        prefs.edit().putLong("last_backup_at", timeMillis).commit()
        _lastBackupAt.value = timeMillis
    }

    fun markSafetyCopy(timeMillis: Long) {
        prefs.edit().putLong("safety_copy_at", timeMillis).commit()
        _safetyCopyAt.value = timeMillis
    }
}
