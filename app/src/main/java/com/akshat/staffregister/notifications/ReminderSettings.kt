package com.akshat.staffregister.notifications

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ReminderKind { FIRST, SECOND, BACKUP }

data class ReminderConfig(
    val enabled: Boolean,        // attendance reminders (first and second half)
    val firstMinutes: Int,
    val secondMinutes: Int,
    val backupEnabled: Boolean,  // weekly "back up your records" reminder
    val backupMinutes: Int
) {
    fun minutesFor(kind: ReminderKind): Int = when (kind) {
        ReminderKind.FIRST -> firstMinutes
        ReminderKind.SECOND -> secondMinutes
        ReminderKind.BACKUP -> backupMinutes
    }

    fun isEnabled(kind: ReminderKind): Boolean = if (kind == ReminderKind.BACKUP) backupEnabled else enabled

    companion object {
        const val DEFAULT_FIRST = 17 * 60        // 5:00 PM
        const val DEFAULT_SECOND = 21 * 60 + 30  // 9:30 PM
        const val DEFAULT_BACKUP = 20 * 60       // 8:00 PM
    }
}

/** Reminder times and "already reminded" state, persisted so reboots don't repeat reminders. */
class ReminderSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<ReminderConfig> = _state.asStateFlow()

    private fun read() = ReminderConfig(
        enabled = prefs.getBoolean("enabled", true),
        firstMinutes = prefs.getInt("first_minutes", ReminderConfig.DEFAULT_FIRST),
        secondMinutes = prefs.getInt("second_minutes", ReminderConfig.DEFAULT_SECOND),
        backupEnabled = prefs.getBoolean("backup_enabled", true),
        backupMinutes = prefs.getInt("backup_minutes", ReminderConfig.DEFAULT_BACKUP)
    )

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("enabled", enabled).commit()
        _state.value = read()
    }

    fun setBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("backup_enabled", enabled).commit()
        _state.value = read()
    }

    fun setTime(kind: ReminderKind, minutesOfDay: Int) {
        val key = when (kind) {
            ReminderKind.FIRST -> "first_minutes"
            ReminderKind.SECOND -> "second_minutes"
            ReminderKind.BACKUP -> "backup_minutes"
        }
        prefs.edit().putInt(key, minutesOfDay).commit()
        _state.value = read()
    }

    fun lastNotifiedDate(kind: ReminderKind): String? = prefs.getString("last_${kind.name}", null)

    fun markNotified(kind: ReminderKind, date: String) {
        prefs.edit().putString("last_${kind.name}", date).commit()
    }

    var lastBackupReminderAt: Long
        get() = prefs.getLong("last_backup_reminder_at", 0L)
        set(value) { prefs.edit().putLong("last_backup_reminder_at", value).commit() }

    var permissionPrompted: Boolean
        get() = prefs.getBoolean("permission_prompted", false)
        set(value) { prefs.edit().putBoolean("permission_prompted", value).commit() }
}

/** e.g. 1050 -> "5:30 PM" */
fun formatMinutes(minutesOfDay: Int): String =
    LocalTime.of(minutesOfDay / 60, minutesOfDay % 60)
        .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
