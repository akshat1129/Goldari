package com.akshat.staffregister.ui.register

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Phase R4 on the phone: the totals mask kept in the real register preferences (scope 6.3). */
@RunWith(AndroidJUnit4::class)
class TotalsMaskTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs = context.getSharedPreferences("register", Context.MODE_PRIVATE)

    @Before fun setUp() { prefs.edit().clear().commit() }
    @After fun tearDown() { prefs.edit().clear().commit() }

    @Test fun totalsStartShown() {
        assertFalse(RegisterSettings(context).totalsMasked.value)
    }

    @Test fun maskTogglesAndShowsAgain() {
        val settings = RegisterSettings(context)
        settings.toggleTotalsMasked()
        assertTrue(settings.totalsMasked.value)
        settings.toggleTotalsMasked()
        assertFalse(settings.totalsMasked.value)
    }

    @Test fun maskSurvivesRestart() {
        RegisterSettings(context).setTotalsMasked(true)
        // A new instance reads the preferences again, as the app does after it is closed and opened.
        assertTrue(RegisterSettings(context).totalsMasked.value)
    }

    @Test fun maskDoesNotDisturbTheEntryFormChoice() {
        val settings = RegisterSettings(context)
        settings.lastChoiceMoney = true
        settings.setTotalsMasked(true)
        settings.setTotalsMasked(false)
        assertTrue(RegisterSettings(context).lastChoiceMoney)
    }

    @Test fun maskedTextHidesTheSizeOfTheAmount() {
        // The same fixed text stands for any amount, and it has no digits.
        assertEquals("₹ ••••", RegisterSettings.MASKED_AMOUNT)
        assertFalse(RegisterSettings.MASKED_AMOUNT.any { it.isDigit() })
    }
}
