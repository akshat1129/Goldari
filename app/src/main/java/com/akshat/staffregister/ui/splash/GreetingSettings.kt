package com.akshat.staffregister.ui.splash

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The optional name used in the greeting, and when the entrance animation last played. */
class GreetingSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("greeting", Context.MODE_PRIVATE)

    private val _name = MutableStateFlow(prefs.getString("name", "") ?: "")
    val name: StateFlow<String> = _name.asStateFlow()

    fun setName(value: String) {
        val clean = value.trim().take(30)
        prefs.edit().putString("name", clean).commit()
        _name.value = clean
    }

    val lastShownAt: Long get() = prefs.getLong("last_shown_at", 0L)

    fun markShown(nowMillis: Long) {
        prefs.edit().putLong("last_shown_at", nowMillis).commit()
    }
}
