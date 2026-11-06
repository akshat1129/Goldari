package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.AttendanceStatus.ABSENT
import com.akshat.staffregister.domain.model.AttendanceStatus.PRESENT
import com.akshat.staffregister.domain.model.DayStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WageCalculatorTest {
    private val rate = 50_000L // Rs 500

    @Test fun fullDay() = assertEquals(50_000L, WageCalculator.earnedPaise(rate, PRESENT, PRESENT))
    @Test fun firstHalfOnly() = assertEquals(25_000L, WageCalculator.earnedPaise(rate, PRESENT, ABSENT))
    @Test fun secondHalfOnly() = assertEquals(25_000L, WageCalculator.earnedPaise(rate, ABSENT, PRESENT))
    @Test fun fullAbsence() = assertEquals(0L, WageCalculator.earnedPaise(rate, ABSENT, ABSENT))

    @Test fun incompleteDaysEarnNothingYet() {
        assertNull(WageCalculator.earnedPaise(rate, PRESENT, null))
        assertNull(WageCalculator.earnedPaise(rate, null, ABSENT))
        assertNull(WageCalculator.earnedPaise(rate, ABSENT, null))
        assertNull(WageCalculator.earnedPaise(rate, null, null))
    }

    @Test fun halfDayRoundsHalfUp() =
        assertEquals(25_001L, WageCalculator.earnedPaise(50_001L, PRESENT, ABSENT))

    @Test fun dayStatusForAllNineCombinations() {
        val s = listOf(PRESENT, ABSENT, null)
        for (a in s) for (b in s) {
            val expected = when {
                a == null || b == null -> DayStatus.INCOMPLETE
                a == PRESENT && b == PRESENT -> DayStatus.FULL_DAY
                a == ABSENT && b == ABSENT -> DayStatus.ABSENT
                else -> DayStatus.HALF_DAY
            }
            assertEquals("$a/$b", expected, WageCalculator.dayStatus(a, b))
        }
    }
}
