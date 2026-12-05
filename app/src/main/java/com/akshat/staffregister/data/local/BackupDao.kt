package com.akshat.staffregister.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

/** Bulk read / replace of every table (backup and restore), plus a few counts. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM employees") suspend fun employees(): List<EmployeeEntity>
    @Query("SELECT * FROM wage_rates") suspend fun wageRates(): List<WageRateEntity>
    @Query("SELECT * FROM attendance") suspend fun attendance(): List<AttendanceEntity>
    @Query("SELECT * FROM ledger_transactions") suspend fun ledger(): List<LedgerTransactionEntity>
    @Query("SELECT * FROM audit_log") suspend fun audit(): List<AuditLogEntity>
    @Query("SELECT * FROM parties") suspend fun parties(): List<PartyEntity>
    @Query("SELECT * FROM register_entries") suspend fun registerEntries(): List<RegisterEntryEntity>
    @Query("SELECT * FROM item_categories") suspend fun itemCategories(): List<ItemCategoryEntity>
    @Query("SELECT * FROM items") suspend fun items(): List<ItemEntity>
    @Query("SELECT * FROM bills") suspend fun bills(): List<BillEntity>
    @Query("SELECT * FROM bill_lines") suspend fun billLines(): List<BillLineEntity>

    @Insert suspend fun insertEmployees(rows: List<EmployeeEntity>)
    @Insert suspend fun insertWageRates(rows: List<WageRateEntity>)
    @Insert suspend fun insertAttendance(rows: List<AttendanceEntity>)
    @Insert suspend fun insertLedger(rows: List<LedgerTransactionEntity>)
    @Insert suspend fun insertAudit(rows: List<AuditLogEntity>)
    @Insert suspend fun insertParties(rows: List<PartyEntity>)
    @Insert suspend fun insertRegisterEntries(rows: List<RegisterEntryEntity>)
    @Insert suspend fun insertItemCategories(rows: List<ItemCategoryEntity>)
    @Insert suspend fun insertItems(rows: List<ItemEntity>)
    @Insert suspend fun insertBills(rows: List<BillEntity>)
    @Insert suspend fun insertBillLines(rows: List<BillLineEntity>)

    @Query("DELETE FROM audit_log") suspend fun clearAudit()
    /** Clears the audit log except rows about the given entity types (used by a version 1 restore). */
    @Query("DELETE FROM audit_log WHERE entityType NOT IN (:keepTypes)")
    suspend fun clearAuditExcept(keepTypes: List<String>)
    @Query("DELETE FROM ledger_transactions") suspend fun clearLedger()
    @Query("DELETE FROM attendance") suspend fun clearAttendance()
    @Query("DELETE FROM wage_rates") suspend fun clearWageRates()
    @Query("DELETE FROM employees") suspend fun clearEmployees()
    @Query("DELETE FROM register_entries") suspend fun clearRegisterEntries()
    @Query("DELETE FROM parties") suspend fun clearParties()
    @Query("DELETE FROM items") suspend fun clearItems()
    @Query("DELETE FROM item_categories") suspend fun clearItemCategories()
    @Query("DELETE FROM bill_lines") suspend fun clearBillLines()
    @Query("DELETE FROM bills") suspend fun clearBills()
    @Query("UPDATE bills SET partyId = :partyId WHERE id = :billId") suspend fun setBillParty(billId: String, partyId: String)

    @Query("SELECT COUNT(*) FROM employees") suspend fun employeeCount(): Int
    @Query("SELECT COUNT(*) FROM items") suspend fun itemCount(): Int
    @Query("SELECT COUNT(*) FROM bills") suspend fun billCount(): Int
    @Query("SELECT COUNT(*) FROM attendance WHERE employeeId = :employeeId")
    suspend fun attendanceCount(employeeId: String): Int
    /** Manual payments and advances (wage credits are not counted). */
    @Query("SELECT COUNT(*) FROM ledger_transactions WHERE employeeId = :employeeId AND attendanceRecordId IS NULL")
    suspend fun paymentCount(employeeId: String): Int
}
