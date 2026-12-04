package com.akshat.staffregister.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderLogicTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(h: Int, m: Int) = ZonedDateTime.of(2026, 11, 6, h, m, 0, 0, zone)

    private val fivePm = 17 * 60
    private val nineThirtyPm = 21 * 60 + 30

    @Test fun beforeTodaysTimeSchedulesToday() =
        assertEquals(at(17, 0), ReminderTimes.nextTrigger(at(9, 0), fivePm))

    @Test fun afterTodaysTimeSchedulesTomorrow() =
        assertEquals(at(17, 0).plusDays(1), ReminderTimes.nextTrigger(at(17, 30), fivePm))

    @Test fun exactlyAtTheTimeSchedulesTomorrow() =
        assertEquals(at(17, 0).plusDays(1), ReminderTimes.nextTrigger(at(17, 0), fivePm))

    @Test fun secondReminderDefault() =
        assertEquals(at(21, 30), ReminderTimes.nextTrigger(at(18, 0), nineThirtyPm))

    @Test fun reminderSkippedWhenEveryoneIsMarked() =
        assertFalse(ReminderDecision.shouldNotify(unmarkedCount = 0, alreadyNotifiedToday = false))

    @Test fun reminderSentWhenSomeoneIsUnmarked() =
        assertTrue(ReminderDecision.shouldNotify(unmarkedCount = 2, alreadyNotifiedToday = false))

    @Test fun reminderNotRepeatedTheSameDay() =
        assertFalse(ReminderDecision.shouldNotify(unmarkedCount = 2, alreadyNotifiedToday = true))
}
