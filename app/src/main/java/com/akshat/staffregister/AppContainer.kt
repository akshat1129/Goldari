package com.akshat.staffregister

import android.content.Context
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.data.repository.AttendanceRepository
import com.akshat.staffregister.data.repository.EmployeeRepository
import com.akshat.staffregister.data.repository.LedgerRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** Simple manual dependency container, created once in [StaffApp]. */
class AppContainer(context: Context) {
    val database: StaffDatabase = StaffDatabase.build(context)
    val attendanceRepository = AttendanceRepository(database)
    val employeeRepository = EmployeeRepository(database, attendanceRepository)
    val ledgerRepository = LedgerRepository(database)

    /** Set by the employee calendar to ask the Attendance register to show a specific date. */
    val attendanceDateRequest = MutableStateFlow<String?>(null)
}
