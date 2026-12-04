package com.akshat.staffregister.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import com.akshat.staffregister.domain.PinLogic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the PIN's salted hash is kept. Never the PIN itself. */
interface PinStore {
    var salt: ByteArray?
    var hash: ByteArray?
}

class PrefsPinStore(context: Context) : PinStore {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("security", Context.MODE_PRIVATE)

    override var salt: ByteArray?
        get() = prefs.getString("pin_salt", null)?.let { Base64.decode(it, Base64.NO_WRAP) }
        set(value) { prefs.edit().putString("pin_salt", value?.let { Base64.encodeToString(it, Base64.NO_WRAP) }).commit() }

    override var hash: ByteArray?
        get() = prefs.getString("pin_hash", null)?.let { Base64.decode(it, Base64.NO_WRAP) }
        set(value) { prefs.edit().putString("pin_hash", value?.let { Base64.encodeToString(it, Base64.NO_WRAP) }).commit() }
}

/**
 * The PIN lock for Register and Billing (scope 12.2). Locked whenever a PIN is set and it has not
 * been entered in this visit. Unlocking lasts until the app has been in the background for a minute
 * (or the app is closed). Attendance never asks for it.
 */
class PinLock(private val store: PinStore, private val clock: () -> Long = System::currentTimeMillis) {
    private val _hasPin = MutableStateFlow(store.hash != null)
    val hasPin: StateFlow<Boolean> = _hasPin.asStateFlow()

    private val _locked = MutableStateFlow(store.hash != null)
    /** True while Register and Billing must ask for the PIN. */
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var backgroundSince: Long? = null
    private var wrongInARow = 0
    private var lastWrongAt = 0L

    /** Milliseconds to wait before the next try after several wrong ones (0 = may try). */
    fun waitMs(): Long = PinLogic.waitMs(wrongInARow, lastWrongAt, clock())

    /** True when [pin] is right; the lock then opens. Wrong tries count towards a short pause. */
    fun unlock(pin: String): Boolean {
        if (waitMs() > 0) return false
        if (check(pin)) {
            wrongInARow = 0
            _locked.value = false
            return true
        }
        wrongInARow++
        lastWrongAt = clock()
        return false
    }

    /** Checks [pin] against the stored hash without changing anything. */
    fun check(pin: String): Boolean {
        val salt = store.salt ?: return false
        val hash = store.hash ?: return false
        return PinLogic.matches(pin, salt, hash)
    }

    /** Sets (or replaces) the PIN. The app stays unlocked for this visit. */
    fun setPin(pin: String): Boolean {
        if (!PinLogic.isValid(pin)) return false
        val salt = PinLogic.newSalt()
        store.salt = salt
        store.hash = PinLogic.hash(pin, salt)
        _hasPin.value = true
        _locked.value = false
        wrongInARow = 0
        return true
    }

    /** Turns the PIN off (after the current PIN, or the phone's own screen lock, was confirmed). */
    fun removePin() {
        store.hash = null
        store.salt = null
        _hasPin.value = false
        _locked.value = false
        wrongInARow = 0
    }

    fun onBackground() {
        backgroundSince = clock()
    }

    fun onForeground() {
        if (_hasPin.value && PinLogic.shouldRelock(backgroundSince, clock())) _locked.value = true
        backgroundSince = null
    }
}
