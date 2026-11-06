package com.akshat.staffregister.domain.model

/** A half-day is either PRESENT or ABSENT. "Unmarked" is represented by null, never by ABSENT. */
enum class AttendanceStatus { PRESENT, ABSENT }

enum class Half { FIRST, SECOND }

/** Day-level result derived from the two halves. Drives row colour and the calendar. */
enum class DayStatus {
    FULL_DAY,   // Present + Present  -> green
    HALF_DAY,   // Present + Absent   -> yellow
    ABSENT,     // Absent + Absent    -> red
    INCOMPLETE  // any half unmarked  -> grey
}
