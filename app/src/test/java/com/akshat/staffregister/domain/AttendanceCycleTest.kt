package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.AttendanceStatus.ABSENT
import com.akshat.staffregister.domain.model.AttendanceStatus.PRESENT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AttendanceCycleTest {
    @Test fun notMarkedBecomesPresent() = assertEquals(PRESENT, AttendanceCycle.next(null))
    @Test fun presentBecomesAbsent() = assertEquals(ABSENT, AttendanceCycle.next(PRESENT))
    @Test fun absentGoesBackToNotMarked() = assertNull(AttendanceCycle.next(ABSENT))

    @Test fun threeTapsReturnToTheStart() {
        val start = null
        val afterThree = AttendanceCycle.next(AttendanceCycle.next(AttendanceCycle.next(start)))
        assertEquals(start, afterThree)
    }
}
