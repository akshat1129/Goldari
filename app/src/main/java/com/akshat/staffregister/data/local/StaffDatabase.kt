package com.akshat.staffregister.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        EmployeeEntity::class,
        WageRateEntity::class,
        AttendanceEntity::class,
        LedgerTransactionEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class StaffDatabase : RoomDatabase() {
    abstract fun employeeDao(): EmployeeDao
    abstract fun wageRateDao(): WageRateDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun auditDao(): AuditDao
    abstract fun backupDao(): BackupDao

    companion object {
        fun build(context: Context): StaffDatabase =
            Room.databaseBuilder(context.applicationContext, StaffDatabase::class.java, "staff_register.db")
                .build()
    }
}
