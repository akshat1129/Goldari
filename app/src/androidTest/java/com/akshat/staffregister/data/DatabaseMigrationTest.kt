package com.akshat.staffregister.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.akshat.staffregister.data.local.PartyEntity
import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.domain.model.RegisterEntryType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The shop phone holds real attendance data in database version 1. This builds a version 1
 * database from the exported schema (schemas/.../1.json), fills it with records, then opens it with
 * the app's own Room setup, exactly as the updated app will on the phone. Room runs the 1 -> 2
 * upgrade and checks the result against the version 2 schema as it opens; any mismatch throws.
 *
 * (Room's MigrationTestHelper is not used: it needs a newer kotlinx-serialization than the app
 * ships, and changing the app's libraries just for a test helper is not worth the risk.)
 */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    private val dbName = "migration-test.db"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Before @After fun cleanUp() {
        context.deleteDatabase(dbName)
    }

    private fun schema(version: Int): JSONObject {
        val path = "com.akshat.staffregister.data.local.StaffDatabase/$version.json"
        val text = instrumentation.context.assets.open(path).bufferedReader().use { it.readText() }
        return JSONObject(text).getJSONObject("database")
    }

    /** Creates the tables, indices and Room bookkeeping of version 1, then the shop's records. */
    private fun createVersion1Database() {
        val v1 = schema(1)
        val file = context.getDatabasePath(dbName).apply { parentFile?.mkdirs() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            val entities = v1.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = v1.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.version = 1

            db.execSQL("INSERT INTO employees (id, name, isActive, notes, createdAt, updatedAt) VALUES ('e1', 'Ravi', 1, 'driver', 1, 2)")
            db.execSQL("INSERT INTO employees (id, name, isActive, notes, createdAt, updatedAt) VALUES ('e2', 'Sunil', 0, NULL, 1, 2)")
            db.execSQL("INSERT INTO wage_rates (id, employeeId, effectiveFrom, dailyWagePaise) VALUES ('r1', 'e1', '2026-01-01', 50000)")
            db.execSQL(
                "INSERT INTO attendance (id, employeeId, workDate, firstHalf, secondHalf, appliedDailyWagePaise, createdAt, updatedAt) " +
                    "VALUES ('a1', 'e1', '2026-11-01', 'PRESENT', 'ABSENT', 50000, 3, 4)"
            )
            db.execSQL(
                "INSERT INTO ledger_transactions (id, employeeId, transactionDate, type, signedAmountPaise, note, attendanceRecordId, createdAt, updatedAt) " +
                    "VALUES ('t1', 'e1', '2026-11-01', 'WAGE_EARNED', 25000, NULL, 'a1', 5, 6)"
            )
            db.execSQL(
                "INSERT INTO ledger_transactions (id, employeeId, transactionDate, type, signedAmountPaise, note, attendanceRecordId, createdAt, updatedAt) " +
                    "VALUES ('t2', 'e1', '2026-11-05', 'WAGE_PAYMENT', -10000, 'cash', NULL, 7, 8)"
            )
            db.execSQL(
                "INSERT INTO audit_log (entityType, entityId, action, beforeValue, afterValue, changedAt) " +
                    "VALUES ('attendance', 'a1', 'SET_FIRST', 'UNMARKED', 'PRESENT', 9)"
            )
        } finally {
            db.close()
        }
    }

    @Test fun upgradeKeepsEveryExistingRecordAndTheRegisterWorks() = runBlocking {
        createVersion1Database()

        // Opened exactly as the app does (no destructive fallback): Room upgrades and validates here.
        val db = Room.databaseBuilder(context, StaffDatabase::class.java, dbName).build()
        try {
            val backup = db.backupDao()
            assertEquals(listOf("e1", "e2"), backup.employees().map { it.id }.sorted())
            assertEquals("driver", db.employeeDao().getById("e1")?.notes)
            assertEquals(1, backup.wageRates().size)
            assertEquals(1, backup.attendance().size)
            assertEquals(2, backup.ledger().size)
            assertEquals(1, backup.audit().size)
            assertEquals(15_000L, db.ledgerDao().getBalance("e1"))

            // Upgraded to version 2 with the version 2 schema's identity.
            val sql = db.openHelper.readableDatabase
            assertEquals(2, sql.version)
            sql.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use { c ->
                c.moveToFirst()
                assertEquals(schema(2).getString("identityHash"), c.getString(0))
            }

            // The new tables start empty and accept register data, including the foreign key.
            assertEquals(0, backup.parties().size)
            assertEquals(0, backup.registerEntries().size)
            val register = db.registerDao()
            register.insertParty(PartyEntity("p1", "Sharma Stores", PartyType.CUSTOMER, RegisterBook.MAIN, createdAt = 1, updatedAt = 1))
            register.insertEntry(
                RegisterEntryEntity(
                    "re1", partyId = "p1", entryDate = "2026-12-05", type = RegisterEntryType.CREDIT_SALE,
                    signedAmountPaise = 2_700_000, createdAt = 2, updatedAt = 2
                )
            )
            register.insertEntry(
                RegisterEntryEntity(
                    "re2", oneOffName = "Walk-in", entryDate = "2026-12-05", type = RegisterEntryType.CREDIT_SALE,
                    signedAmountPaise = 50_000, settledToday = true, createdAt = 3, updatedAt = 3
                )
            )
            assertEquals(listOf("Sharma Stores"), register.observeParties(RegisterBook.MAIN).first().map { it.name })
            val today = register.observeEntriesOn("2026-12-05").first()
            assertEquals(2, today.size)
            assertNull(today.last().partyId)
        } finally {
            db.close()
        }
    }

    @Test fun reopeningAnUpgradedDatabaseChangesNothing() = runBlocking {
        createVersion1Database()
        Room.databaseBuilder(context, StaffDatabase::class.java, dbName).build().apply {
            backupDao().employees(); close()
        }
        val db = Room.databaseBuilder(context, StaffDatabase::class.java, dbName).build()
        try {
            assertEquals(2, db.backupDao().employees().size)
            assertEquals(2, db.backupDao().ledger().size)
        } finally {
            db.close()
        }
    }
}
