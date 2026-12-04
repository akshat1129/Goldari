package com.akshat.staffregister.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.akshat.staffregister.StaffApp
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.domain.BackupReminderLogic
import com.akshat.staffregister.domain.ReminderDecision
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = ReminderScheduler.kindFrom(intent) ?: return
        val app = context.applicationContext as StaffApp
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // Chain the next day's alarm first, so a failure below never stops future reminders.
                ReminderScheduler.scheduleAll(app)

                val container = app.container
                val settings = container.reminderSettings
                if (!settings.state.value.isEnabled(kind)) return@launch

                when (kind) {
                    ReminderKind.FIRST, ReminderKind.SECOND -> {
                        val today = Dates.today()
                        val dao = container.database.attendanceDao()
                        val unmarked = if (kind == ReminderKind.FIRST) dao.countUnmarkedFirstHalf(today)
                        else dao.countUnmarkedSecondHalf(today)
                        val alreadySent = settings.lastNotifiedDate(kind) == today
                        if (ReminderDecision.shouldNotify(unmarked, alreadySent)) {
                            Notifications.postReminder(app, kind)
                            settings.markNotified(kind, today)
                        }
                    }
                    ReminderKind.BACKUP -> {
                        val now = System.currentTimeMillis()
                        val backup = container.backupSettings
                        val lastBackup = backup.lastBackupAt.value
                        val hasData = container.database.backupDao().employeeCount() > 0
                        if (BackupReminderLogic.shouldRemind(now, lastBackup, backup.baselineAt, settings.lastBackupReminderAt, hasData)) {
                            Notifications.postBackupReminder(app, BackupReminderLogic.daysSince(now, lastBackup))
                            settings.lastBackupReminderAt = now
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
