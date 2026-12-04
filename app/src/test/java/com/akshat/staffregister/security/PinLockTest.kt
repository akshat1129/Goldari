package com.akshat.staffregister.security

import com.akshat.staffregister.domain.PinLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase S1: the optional PIN for Register and Billing (scope 12.2). */
class PinLockTest {
    private class MemoryStore : PinStore {
        override var salt: ByteArray? = null
        override var hash: ByteArray? = null
    }

    private var now = 1_000_000L
    private val store = MemoryStore()
    private fun lock() = PinLock(store) { now }

    @Test fun onlyFourDigitsAreAPin() {
        assertTrue(PinLogic.isValid("0420"))
        assertFalse(PinLogic.isValid("420"))
        assertFalse(PinLogic.isValid("04201"))
        assertFalse(PinLogic.isValid("04a0"))
        assertFalse(lock().setPin("12"))
    }

    @Test fun offByDefaultSoNothingIsLocked() {
        val l = lock()
        assertFalse(l.hasPin.value)
        assertFalse(l.locked.value)
        l.onBackground(); now += 10 * 60_000; l.onForeground()
        assertFalse(l.locked.value)
    }

    @Test fun thePinIsStoredOnlyAsASaltedHash() {
        lock().setPin("2580")
        val hash = store.hash!!
        assertEquals(32, hash.size)
        assertFalse(String(hash, Charsets.ISO_8859_1).contains("2580"))
        // The same PIN with another salt gives another hash.
        val other = PinLogic.hash("2580", PinLogic.newSalt())
        assertNotEquals(hash.toList(), other.toList())
        assertTrue(PinLogic.matches("2580", store.salt!!, hash))
        assertFalse(PinLogic.matches("2581", store.salt!!, hash))
    }

    @Test fun aSetPinLocksTheNextVisitAndOpensWithTheRightPin() {
        lock().setPin("2580")
        val next = lock() // the app opened again
        assertTrue(next.hasPin.value)
        assertTrue(next.locked.value)
        assertFalse(next.unlock("1111"))
        assertTrue(next.locked.value)
        assertTrue(next.unlock("2580"))
        assertFalse(next.locked.value)
    }

    @Test fun relocksAfterAMinuteInTheBackgroundOnly() {
        val l = lock()
        l.setPin("2580")
        l.onBackground(); now += 59_000; l.onForeground()
        assertFalse(l.locked.value)
        l.onBackground(); now += 60_000; l.onForeground()
        assertTrue(l.locked.value)
    }

    @Test fun fiveWrongTriesMeanAShortPause() {
        lock().setPin("2580")
        val l = lock()
        repeat(5) { assertFalse(l.unlock("0000")) }
        assertEquals(PinLogic.PAUSE_MS, l.waitMs())
        assertFalse(l.unlock("2580")) // even the right PIN waits
        now += PinLogic.PAUSE_MS
        assertEquals(0L, l.waitMs())
        assertTrue(l.unlock("2580"))
    }

    @Test fun changingAndRemovingThePin() {
        val l = lock()
        l.setPin("2580")
        assertTrue(l.check("2580"))
        l.setPin("1397")
        assertFalse(l.check("2580"))
        assertTrue(l.check("1397"))
        l.removePin()
        assertNull(store.hash)
        assertNull(store.salt)
        assertFalse(l.hasPin.value)
        assertFalse(lock().locked.value)
    }
}
