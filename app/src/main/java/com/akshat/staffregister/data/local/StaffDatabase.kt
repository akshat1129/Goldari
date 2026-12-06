package com.akshat.staffregister.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        EmployeeEntity::class,
        WageRateEntity::class,
        AttendanceEntity::class,
        LedgerTransactionEntity::class,
        AuditLogEntity::class,
        PartyEntity::class,
        RegisterEntryEntity::class,
        ItemCategoryEntity::class,
        ItemEntity::class,
        BillEntity::class,
        BillLineEntity::class
    ],
    version = 7,
    exportSchema = true,
    // Every upgrade only adds tables or columns, so the shop's existing records are kept.
    // Never add a destructive fallback here.
    autoMigrations = [
        AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7)
    ]
)
abstract class StaffDatabase : RoomDatabase() {
    abstract fun employeeDao(): EmployeeDao
    abstract fun wageRateDao(): WageRateDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun auditDao(): AuditDao
    abstract fun backupDao(): BackupDao
    abstract fun registerDao(): RegisterDao
    abstract fun catalogueDao(): CatalogueDao
    abstract fun billDao(): BillDao

    companion object {
        fun build(context: Context): StaffDatabase =
            Room.databaseBuilder(context.applicationContext, StaffDatabase::class.java, "staff_register.db")
                .build()
    }
}
