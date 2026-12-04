package com.akshat.staffregister

import android.app.Application
import com.akshat.staffregister.notifications.Notifications
import com.akshat.staffregister.notifications.ReminderScheduler

class StaffApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannel(this)
        ReminderScheduler.scheduleAll(this)
    }
}
