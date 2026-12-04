package com.akshat.staffregister.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupReminderLogicTest {
    private val day = 24 * 3_600_000L
    private val now = 100 * day

    @Test fun noReminderWhenThereIsNoDataToLose() =
        assertFalse(BackupReminderLogic.shouldRemind(now, 0, now - 30 * day, 0, hasData = false))

    @Test fun noReminderWhenBackupIsFresh() =
        assertFalse(BackupReminderLogic.shouldRemind(now, now - 2 * day, now - 50 * day, 0, hasData = true))

    @Test fun remindsWhenLastBackupIsAWeekOld() =
        assertTrue(BackupReminderLogic.shouldRemind(now, now - 7 * day, now - 50 * day, 0, hasData = true))

    @Test fun neverBackedUpCountsFromTheFirstRun() {
        assertFalse(BackupReminderLogic.shouldRemind(now, 0, now - 3 * day, 0, hasData = true))
        assertTrue(BackupReminderLogic.shouldRemind(now, 0, now - 8 * day, 0, hasData = true))
    }

    @Test fun doesNotRepeatWithinAWeek() =
        assertFalse(BackupReminderLogic.shouldRemind(now, now - 20 * day, now - 50 * day, now - 2 * day, hasData = true))

    @Test fun remindsAgainAfterAWeekEvenIfStillNotBackedUp() =
        assertTrue(BackupReminderLogic.shouldRemind(now, now - 20 * day, now - 50 * day, now - 7 * day, hasData = true))

    @Test fun weeklyRemindersDoNotDriftALaterDayEachWeek() {
        // Reminded 7 days minus a few seconds ago (alarm fires slightly earlier in the time of day).
        val remindedAt = now - 7 * day + 5_000
        assertTrue(BackupReminderLogic.shouldRemind(now, now - 20 * day, now - 50 * day, remindedAt, hasData = true))
    }

    @Test fun daysSince() {
        assertNull(BackupReminderLogic.daysSince(now, 0))
        assertEquals(9L, BackupReminderLogic.daysSince(now, now - 9 * day - 1_000))
    }
}
