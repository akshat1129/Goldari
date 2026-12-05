package com.akshat.staffregister.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.akshat.staffregister.data.backup.BackupRepository
import com.akshat.staffregister.data.backup.BackupSettings
import com.akshat.staffregister.data.backup.BackupSnapshot
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.EmployeeEntity
import com.akshat.staffregister.data.local.ItemCategoryEntity
import com.akshat.staffregister.data.local.ItemEntity
import com.akshat.staffregister.data.local.PartyEntity
import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.PricingUnit
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.domain.model.RegisterEntryType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Restoring a backup on a real Room database: version 1 files must leave the register alone. */
@RunWith(AndroidJUnit4::class)
class BackupRestoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: StaffDatabase
    private lateinit var repo: BackupRepository
    private lateinit var safetyDir: File

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, StaffDatabase::class.java).build()
        safetyDir = File(context.cacheDir, "restore-test").apply { deleteRecursively(); mkdirs() }
        repo = BackupRepository(db, BackupSettings(context), safetyDir)
    }

    @After fun tearDown() {
        db.close()
        safetyDir.deleteRecursively()
    }

    private val party = PartyEntity("p1", "Sharma Stores", PartyType.CUSTOMER, RegisterBook.MAIN, createdAt = 1, updatedAt = 1)
    private val entry = RegisterEntryEntity(
        "re1", partyId = "p1", entryDate = "2026-12-01", type = RegisterEntryType.CREDIT_SALE,
        signedAmountPaise = 2_700_000, createdAt = 2, updatedAt = 2
    )

    /** The phone today: one employee plus some register data and a register audit row. */
    private fun seedPhone() = runBlocking {
        db.employeeDao().insert(EmployeeEntity("old", "Old Employee", createdAt = 1, updatedAt = 1))
        db.registerDao().insertParty(party)
        db.registerDao().insertEntry(entry)
        db.auditDao().insert(AuditLogEntity(entityType = "party", entityId = "p1", action = "ADDED", changedAt = 1))
        db.auditDao().insert(AuditLogEntity(entityType = "attendance", entityId = "x", action = "SET_FIRST", changedAt = 2))
    }

    private fun attendanceSnapshot(version: Int) = BackupSnapshot(
        createdAt = 100,
        employees = listOf(EmployeeEntity("e1", "Ravi", createdAt = 1, updatedAt = 1)),
        wageRates = emptyList(), attendance = emptyList(), ledger = emptyList(),
        audit = listOf(AuditLogEntity(id = 1, entityType = "attendance", entityId = "a1", action = "SET_FIRST", changedAt = 3)),
        formatVersion = version
    )

    @Test fun version1RestoreReplacesAttendanceButKeepsTheRegister() = runBlocking {
        seedPhone()
        val summary = repo.restore(attendanceSnapshot(version = 1))

        val dao = db.backupDao()
        assertTrue(summary.attendanceOnly)
        assertEquals(listOf("e1"), dao.employees().map { it.id })
        assertEquals(listOf(party), dao.parties())
        assertEquals(listOf(entry), dao.registerEntries())

        val audit = dao.audit()
        assertTrue("register audit row kept", audit.any { it.entityType == "party" })
        assertFalse("old attendance audit row replaced", audit.any { it.entityId == "x" })
        assertTrue("backup's audit row restored", audit.any { it.entityId == "a1" })
        assertTrue("restore recorded", audit.any { it.action == "RESTORED" })
    }

    @Test fun version2RestoreReplacesEverythingIncludingTheRegister() = runBlocking {
        seedPhone()
        val newParty = party.copy(id = "p2", name = "Gupta Oils", type = PartyType.SUPPLIER, book = RegisterBook.LOCAL)
        val snapshot = attendanceSnapshot(version = 2).copy(parties = listOf(newParty), registerEntries = emptyList())
        val summary = repo.restore(snapshot)

        val dao = db.backupDao()
        assertFalse(summary.attendanceOnly)
        assertEquals(1, summary.parties)
        assertEquals(listOf(newParty), dao.parties())
        assertTrue(dao.registerEntries().isEmpty())
        assertFalse(dao.audit().any { it.entityType == "party" })
    }

    private val category = ItemCategoryEntity("c1", "Grains", 0)
    private val rice = ItemEntity("i1", "Rice (loose)", "c1", PricingUnit.KG, null, 4_800, createdAt = 4, updatedAt = 4)

    /** The phone also holds an item list with its audit rows (Phase B1). */
    private fun seedItems() = runBlocking {
        db.catalogueDao().insertCategory(category)
        db.catalogueDao().insertItem(rice)
        db.auditDao().insert(AuditLogEntity(entityType = "item", entityId = "i1", action = "ADDED", changedAt = 5))
        db.auditDao().insert(AuditLogEntity(entityType = "item_category", entityId = "c1", action = "ADDED", changedAt = 6))
    }

    @Test fun version2RestoreReplacesTheRegisterButKeepsTheItemList() = runBlocking {
        seedPhone()
        seedItems()
        val newParty = party.copy(id = "p2", name = "Gupta Oils", type = PartyType.SUPPLIER)
        val summary = repo.restore(attendanceSnapshot(version = 2).copy(parties = listOf(newParty)))

        val dao = db.backupDao()
        assertTrue(summary.catalogueKept)
        assertFalse(summary.attendanceOnly)
        assertEquals(listOf(newParty), dao.parties())
        assertEquals(listOf(category), dao.itemCategories())
        assertEquals(listOf(rice), dao.items())
        val audit = dao.audit()
        assertEquals("item audit rows kept", 2, audit.count { it.entityType == "item" || it.entityType == "item_category" })
        assertFalse("register audit rows replaced", audit.any { it.entityType == "party" })
        assertTrue("backup's audit row restored", audit.any { it.entityId == "a1" })
    }

    @Test fun version1RestoreKeepsTheRegisterAndTheItemList() = runBlocking {
        seedPhone()
        seedItems()
        val summary = repo.restore(attendanceSnapshot(version = 1))
        val dao = db.backupDao()
        assertTrue(summary.attendanceOnly)
        assertTrue(summary.catalogueKept)
        assertEquals(listOf(party), dao.parties())
        assertEquals(listOf(rice), dao.items())
        val types = dao.audit().map { it.entityType }
        assertTrue(types.contains("party") && types.contains("item") && types.contains("item_category"))
    }

    @Test fun version3BackupAndRestoreCarriesTheItemList() = runBlocking {
        seedPhone()
        seedItems()
        val text = com.akshat.staffregister.data.backup.BackupCodec.encode(repo.createSnapshot())

        // The list changes after the backup; restoring puts it back as it was.
        val catalogue = com.akshat.staffregister.data.repository.CatalogueRepository(db)
        catalogue.addItem(com.akshat.staffregister.domain.ItemDraft("Jeera", null, PricingUnit.HUNDRED_GRAM, null, 6_000))
        catalogue.deleteCategory("c1")

        val summary = repo.restore(repo.parseAndValidate(text))
        val dao = db.backupDao()
        assertFalse(summary.catalogueKept)
        assertEquals(1, summary.items)
        assertEquals(listOf(category), dao.itemCategories())
        assertEquals(listOf(rice), dao.items())
        assertEquals(listOf(party), dao.parties())
    }

    @Test fun snapshotOfThePhoneIncludesTheRegister() = runBlocking {
        seedPhone()
        val snapshot = repo.createSnapshot()
        assertEquals(listOf(party), snapshot.parties)
        assertEquals(listOf(entry), snapshot.registerEntries)
        assertEquals(3, snapshot.formatVersion)
    }

    /** Phase R2: a linked customer and supplier with a set-off go through a backup and restore intact. */
    @Test fun linksAndSetOffsSurviveBackupAndRestore() = runBlocking {
        val register = com.akshat.staffregister.data.repository.RegisterRepository(db) { "2026-12-05" }
        val customer = register.addParty(
            com.akshat.staffregister.data.repository.PartyDraft("Ramesh", PartyType.CUSTOMER, RegisterBook.MAIN, null, null)
        )!!
        val supplier = register.addLinkedParty(customer)!!
        register.addEntry(customer, RegisterEntryType.CREDIT_SALE, "2026-12-01", 500_000, null)
        register.addEntry(supplier, RegisterEntryType.PURCHASE_ON_CREDIT, "2026-12-01", 300_000, null)
        register.setOff(customer, 300_000, "2026-12-05", null)!!

        val snapshot = repo.createSnapshot()
        val text = com.akshat.staffregister.data.backup.BackupCodec.encode(snapshot)
        db.backupDao().clearRegisterEntries()
        db.backupDao().clearParties()
        repo.restore(com.akshat.staffregister.data.backup.BackupCodec.decode(text))

        val dao = db.registerDao()
        assertEquals(supplier, dao.getParty(customer)!!.linkedPartyId)
        assertEquals(customer, dao.getParty(supplier)!!.linkedPartyId)
        assertEquals(200_000L, dao.partyBalance(customer))
        assertEquals(0L, dao.partyBalance(supplier))
        // The restored pair still deletes as one.
        val setOff = db.backupDao().registerEntries().first { it.type == RegisterEntryType.SET_OFF }
        assertEquals(2, register.deleteEntry(setOff.id).size)
    }
}
