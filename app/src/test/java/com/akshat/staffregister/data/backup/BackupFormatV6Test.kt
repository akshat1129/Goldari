package com.akshat.staffregister.data.backup

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Backup format 6 (the time a bill was last edited, Phase B5) and reading format 5 files. */
class BackupFormatV6Test {
    private fun errors(s: BackupSnapshot) = BackupValidator.structuralErrors(s)

    /** The credit bills sample with bill #4 edited at time 90. */
    private fun edited(): BackupSnapshot {
        val s = sampleSnapshotWithCreditBills()
        return s.copy(bills = s.bills.map { if (it.id == "b4") it.copy(editedAt = 90L, updatedAt = 90L) else it })
    }

    @Test fun newBackupsAreVersion6AndKeepTheEditTime() {
        val original = edited()
        val json = JSONObject(BackupCodec.encode(original))
        assertEquals(6, json.getInt("formatVersion"))
        val bills = json.getJSONArray("bills")
        val withEdit = (0 until bills.length()).map { bills.getJSONObject(it) }.filter { it.has("editedAt") }
        assertEquals(listOf("b4"), withEdit.map { it.getString("id") })
        assertEquals(90L, withEdit.single().getLong("editedAt"))

        val decoded = BackupCodec.decode(BackupCodec.encode(original))
        assertEquals(original, decoded)
        assertTrue(errors(decoded).toString(), errors(decoded).isEmpty())
    }

    @Test fun billsNeverEditedCarryNoEditTime() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithCreditBills()))
        val bills = json.getJSONArray("bills")
        assertFalse((0 until bills.length()).any { bills.getJSONObject(it).has("editedAt") })
    }

    @Test fun version5FileReadsAsBeforeWithNoEditMark() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithCreditBills()))
        json.put("formatVersion", 5)
        val decoded = BackupCodec.decode(json.toString())
        assertEquals(sampleSnapshotWithCreditBills().copy(formatVersion = 5), decoded)
        decoded.bills.forEach { assertNull(it.editedAt) }
        assertTrue(errors(decoded).isEmpty())
    }

    @Test fun anOddEditTimeNeverStopsARestore() {
        // A phone clock set back could stamp an edit before the bill; the file must still restore.
        val s = edited()
        val odd = s.copy(bills = s.bills.map { if (it.id == "b4") it.copy(editedAt = 10L) else it })
        assertTrue(errors(odd).isEmpty())
        assertEquals(odd, BackupCodec.decode(BackupCodec.encode(odd)))
    }
}
