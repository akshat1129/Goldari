package com.akshat.staffregister.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Alarms are cleared by a reboot and can drift after clock changes, so schedule them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" ->
                ReminderScheduler.scheduleAll(context)
        }
    }
}
