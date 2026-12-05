package com.akshat.staffregister

import android.app.Application
import com.akshat.staffregister.notifications.Notifications
import com.akshat.staffregister.notifications.ReminderScheduler
import com.akshat.staffregister.sync.DriveScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StaffApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannel(this)
        ReminderScheduler.scheduleAll(this)
        DriveScheduler.schedule(this, container.driveSettings.enabled)
        watchForChanges()
    }

    /** After any change to the records, a Drive backup runs once things settle (scope 12.1). */
    private fun watchForChanges() {
        val tables = arrayOf("employees", "wage_rates", "attendance", "ledger_transactions", "parties", "register_entries", "item_categories", "items", "bills", "bill_lines")
        appScope.launch {
            container.database.invalidationTracker.createFlow(*tables, emitInitialState = false).collect {
                if (container.driveSettings.enabled) DriveScheduler.afterChange(this@StaffApp)
            }
        }
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
