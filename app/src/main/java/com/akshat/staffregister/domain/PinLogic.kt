package com.akshat.staffregister.domain

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The optional PIN for Register and Billing (scope 12.2). Pure rules, unit tested: the PIN is only
 * ever kept as a salted, slow hash; the app relocks after a minute in the background; a few wrong
 * tries in a row make the owner wait a little before trying again.
 */
object PinLogic {
    const val LENGTH = 4
    const val RELOCK_AFTER_MS = 60_000L
    const val TRIES_BEFORE_PAUSE = 5
    const val PAUSE_MS = 30_000L
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256

    /** Exactly four digits. */
    fun isValid(pin: String): Boolean = pin.length == LENGTH && pin.all { it in '0'..'9' }

    fun newSalt(random: SecureRandom = SecureRandom()): ByteArray = ByteArray(16).also { random.nextBytes(it) }

    /** PBKDF2 with HMAC-SHA256: the stored form of a PIN. */
    fun hash(pin: String, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Compares in constant time, so the check does not leak how many bytes matched. */
    fun matches(pin: String, salt: ByteArray, stored: ByteArray, iterations: Int = ITERATIONS): Boolean =
        isValid(pin) && MessageDigest.isEqual(hash(pin, salt, iterations), stored)

    /** True when the app was in the background long enough to lock again. */
    fun shouldRelock(backgroundSince: Long?, now: Long): Boolean =
        backgroundSince != null && now - backgroundSince >= RELOCK_AFTER_MS

    /** Milliseconds still to wait before another try (0 = may try now). */
    fun waitMs(wrongInARow: Int, lastWrongAt: Long, now: Long): Long {
        if (wrongInARow < TRIES_BEFORE_PAUSE) return 0
        return (lastWrongAt + PAUSE_MS - now).coerceAtLeast(0)
    }
}
