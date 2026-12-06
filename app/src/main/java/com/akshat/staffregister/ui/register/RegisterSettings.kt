package com.akshat.staffregister.ui.register

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small remembered choices of the Register lateral. */
class RegisterSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("register", Context.MODE_PRIVATE)

    /** The last choice in the entry form: money (a payment) or goods (a sale or purchase on credit). */
    var lastChoiceMoney: Boolean
        get() = prefs.getBoolean("last_choice_money", false)
        set(value) {
            prefs.edit().putBoolean("last_choice_money", value).apply()
        }

    private val _totalsMasked = MutableStateFlow(prefs.getBoolean(KEY_TOTALS_MASKED, false))

    /**
     * Whether the To receive / To pay totals are masked (Phase R4, scope 6.3). One value for the
     * Register and Local tabs, kept until the owner taps the mask button again, also across launches.
     */
    val totalsMasked: StateFlow<Boolean> = _totalsMasked.asStateFlow()

    fun setTotalsMasked(masked: Boolean) {
        prefs.edit().putBoolean(KEY_TOTALS_MASKED, masked).commit()
        _totalsMasked.value = masked
    }

    fun toggleTotalsMasked() = setTotalsMasked(!_totalsMasked.value)

    companion object {
        const val KEY_TOTALS_MASKED = "totals_masked"

        /** Shown in place of a masked total: the same width whatever the amount, so its size is not given away. */
        const val MASKED_AMOUNT = "₹ ••••"
    }
}
