package com.akshat.staffregister.ui.common

import androidx.compose.ui.graphics.Color
import com.akshat.staffregister.domain.model.DayStatus

object AttendanceColors {
    val Ink = Color(0xFF1B1B1B)
    val FullDay = Color(0xFFC8E6C9)    // green
    val HalfDay = Color(0xFFFFF59D)    // yellow
    val Absent = Color(0xFFFFCDD2)     // red
    val Incomplete = Color(0xFFE0E0E0) // grey

    fun forStatus(status: DayStatus): Color = when (status) {
        DayStatus.FULL_DAY -> FullDay
        DayStatus.HALF_DAY -> HalfDay
        DayStatus.ABSENT -> Absent
        DayStatus.INCOMPLETE -> Incomplete
    }
}
