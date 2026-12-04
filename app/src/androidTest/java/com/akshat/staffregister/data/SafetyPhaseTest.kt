package com.akshat.staffregister.data

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.akshat.staffregister.data.backup.BackupRepository
import com.akshat.staffregister.data.backup.BackupSettings
import com.akshat.staffregister.data.backup.DriveBackupManager
import com.akshat.staffregister.data.backup.DriveRunResult
import com.akshat.staffregister.data.backup.DriveSettings
import com.akshat.staffregister.data.backup.DriveStore
import com.akshat.staffregister.data.local.EmployeeEntity
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.data.repository.EntryDraft
import com.akshat.staffregister.data.repository.PartyDraft
import com.akshat.staffregister.data.repository.RegisterRepository
import com.akshat.staffregister.domain.DriveFile
import com.akshat.staffregister.domain.DriveState
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.domain.model.RegisterEntryType
import com.akshat.staffregister.security.PinLock
import com.akshat.staffregister.security.PrefsPinStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Phase S1 on the phone: the PIN kept in real preferences, and a Drive backup restoring onto a fresh install. */
@RunWith(AndroidJUnit4::class)
class SafetyPhaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var shop: StaffDatabase
    private lateinit var fresh: StaffDatabase
    private lateinit var dir: File

    @Before fun setUp() {
        shop = Room.inMemoryDatabaseBuilder(context, StaffDatabase::class.java).build()
        fresh = Room.inMemoryDatabaseBuilder(context, StaffDatabase::class.java).build()
        dir = File(context.cacheDir, "safety-test").apply { deleteRecursively(); mkdirs() }
        clearPrefs()
    }

    @After fun tearDown() {
        shop.close()
        fresh.close()
        dir.deleteRecursively()
        clearPrefs()
    }

    private fun clearPrefs() {
        context.getSharedPreferences("security", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("drive_backup", Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** Stands in for Google Drive: keeps uploaded files in memory. */
    private class MemoryDrive : DriveStore {
        val files = mutableMapOf<String, Pair<DriveFile, String>>()
        override suspend fun list() = files.values.map { it.first }
        override suspend fun upload(name: String, text: String): DriveFile {
            val f = DriveFile("id${files.size}", name, System.currentTimeMillis())
            files[f.id] = f to text
            return f
        }
        override suspend fun download(id: String) = files.getValue(id).second
        override suspend fun delete(id: String) { files.remove(id) }
    }

    @Test fun thePinSurvivesInPreferencesAsAHashOnly() {
        PinLock(PrefsPinStore(context)).setPin("2580")
        val raw = context.getSharedPreferences("security", Context.MODE_PRIVATE).all
        assertFalse(raw.values.any { it.toString().contains("2580") })
        val reopened = PinLock(PrefsPinStore(context))
        assertTrue(reopened.locked.value)
        assertFalse(reopened.unlock("0000"))
        assertTrue(reopened.unlock("2580"))
        reopened.removePin()
        assertFalse(PinLock(PrefsPinStore(context)).locked.value)
    }

    @Test fun aDriveBackupRestoresOntoAFreshInstallWithAllData() = runBlocking {
        // The shop phone: attendance and register data.
        shop.employeeDao().insert(EmployeeEntity("e1", "Ravi", createdAt = 1, updatedAt = 1))
        val register = RegisterRepository(shop) { "2026-12-05" }
        val sharma = register.addParty(PartyDraft("Sharma Stores", PartyType.CUSTOMER, RegisterBook.MAIN, null, null))!!
        register.addEntry(EntryDraft(sharma, null, RegisterEntryType.CREDIT_SALE, "2026-12-01", 2_700_000))
        register.addPaymentWithDiscount(EntryDraft(sharma, null, RegisterEntryType.PAYMENT_RECEIVED, "2026-12-05", 2_650_000), 50_000)

        val drive = MemoryDrive()
        val status = DriveSettings(context).apply { setEnabled(true) }
        val shopBackup = BackupRepository(shop, BackupSettings(context), File(dir, "shop"))
        assertEquals(DriveRunResult.DONE, DriveBackupManager({ shopBackup.createSnapshot() }, status).backUp(drive))
        assertEquals(DriveState.UP_TO_DATE, status.state.value)

        // A new phone: empty app, restore the Drive copy.
        val newPhone = BackupRepository(fresh, BackupSettings(context), File(dir, "fresh"))
        val text = drive.download(drive.list().single().id)
        newPhone.restore(newPhone.parseAndValidate(text))

        val a = shop.backupDao()
        val b = fresh.backupDao()
        assertEquals(a.employees(), b.employees())
        assertEquals(a.parties(), b.parties())
        assertEquals(a.registerEntries().sortedBy { it.id }, b.registerEntries().sortedBy { it.id })
        assertEquals(0L, fresh.registerDao().partyBalance(sharma))
    }
}
