package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.AttendanceStatus
import com.akshat.staffregister.domain.model.DayStatus

object WageCalculator {

    fun dayStatus(first: AttendanceStatus?, second: AttendanceStatus?): DayStatus {
        if (first == null || second == null) return DayStatus.INCOMPLETE
        val presentHalves = listOf(first, second).count { it == AttendanceStatus.PRESENT }
        return when (presentHalves) {
            2 -> DayStatus.FULL_DAY
            1 -> DayStatus.HALF_DAY
            else -> DayStatus.ABSENT
        }
    }

    /**
     * Wage in paise for a day, or null if the day is not finalized (any half unmarked).
     * Rounding rule: a half day is exactly half the daily wage, rounded half-up to the paisa.
     */
    fun earnedPaise(
        dailyWagePaise: Long,
        first: AttendanceStatus?,
        second: AttendanceStatus?
    ): Long? = when (dayStatus(first, second)) {
        DayStatus.INCOMPLETE -> null
        DayStatus.FULL_DAY -> dailyWagePaise
        DayStatus.HALF_DAY -> (dailyWagePaise + 1) / 2
        DayStatus.ABSENT -> 0L
    }
}
