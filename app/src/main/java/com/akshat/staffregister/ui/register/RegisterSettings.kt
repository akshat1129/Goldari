package com.akshat.staffregister.ui.register

import android.content.Context

/** Small remembered choices of the register's entry form. */
class RegisterSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("register", Context.MODE_PRIVATE)

    /** The last choice in the entry form: money (a payment) or goods (a sale or purchase on credit). */
    var lastChoiceMoney: Boolean
        get() = prefs.getBoolean("last_choice_money", false)
        set(value) {
            prefs.edit().putBoolean("last_choice_money", value).apply()
        }
}
