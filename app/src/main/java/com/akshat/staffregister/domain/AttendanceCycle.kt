package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.AttendanceStatus

/** One tap moves a half through: Not marked -> Present -> Absent -> Not marked. */
object AttendanceCycle {
    fun next(current: AttendanceStatus?): AttendanceStatus? = when (current) {
        null -> AttendanceStatus.PRESENT
        AttendanceStatus.PRESENT -> AttendanceStatus.ABSENT
        AttendanceStatus.ABSENT -> null
    }
}
