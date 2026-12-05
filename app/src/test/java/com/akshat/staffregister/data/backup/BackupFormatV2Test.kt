package com.akshat.staffregister.data.backup

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Backup format 2 (register tables) and reading older format 1 files. */
class BackupFormatV2Test {

    /** What the attendance-only app (format 1) wrote: no register arrays or counts. */
    private fun asVersion1File(s: BackupSnapshot): String {
        val json = JSONObject(BackupCodec.encode(s))
        json.put("formatVersion", 1)
        json.remove("parties")
        json.remove("registerEntries")
        json.getJSONObject("counts").remove("parties")
        json.getJSONObject("counts").remove("registerEntries")
        return json.toString()
    }

    @Test fun newBackupsCarryTheRegisterCounts() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithRegister()))
        assertEquals(BackupCodec.FORMAT_VERSION, json.getInt("formatVersion"))
        assertEquals(2, json.getJSONObject("counts").getInt("parties"))
        assertEquals(5, json.getJSONObject("counts").getInt("registerEntries"))
    }

    @Test fun registerRoundTripKeepsEveryFieldIncludingNulls() {
        val original = sampleSnapshotWithRegister()
        val decoded = BackupCodec.decode(BackupCodec.encode(original))
        assertEquals(original, decoded)
        assertFalse(decoded.isAttendanceOnly)
    }

    @Test fun version1FileStillDecodesAsAttendanceOnly() {
        val decoded = BackupCodec.decode(asVersion1File(sampleSnapshot()))
        assertEquals(1, decoded.formatVersion)
        assertTrue(decoded.isAttendanceOnly)
        assertTrue(decoded.parties.isEmpty())
        assertTrue(decoded.registerEntries.isEmpty())
        assertEquals(sampleSnapshot().copy(formatVersion = 1), decoded)
        assertTrue(BackupValidator.structuralErrors(decoded).isEmpty())
    }

    @Test fun version2FileWithoutRegisterArraysIsRejected() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithRegister()))
        json.remove("registerEntries")
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    @Test fun missingRegisterEntryIsCaughtByCounts() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithRegister()))
        json.getJSONArray("registerEntries").remove(0)
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    @Test fun unknownPartyTypeIsRejected() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithRegister()))
        json.getJSONArray("parties").getJSONObject(0).put("type", "FRIEND")
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    @Test fun versionZeroIsRejected() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshot())).put("formatVersion", 0)
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    // ----- restore dialog wording -----

    @Test fun version1ConfirmationSaysTheRegisterIsKept() {
        val text = BackupMessages.confirmBody(BackupCodec.decode(asVersion1File(sampleSnapshot())))
        assertTrue(text.contains("The Register, the item list and the bills are not changed"))
        assertFalse(text.contains("ALL data"))
        assertFalse(text.contains("customers and suppliers"))
    }

    @Test fun version2ConfirmationListsRegisterAndWarnsItReplacesEverything() {
        val text = BackupMessages.confirmBody(sampleSnapshotWithRegister())
        assertTrue(text.contains("• 2 customers and suppliers"))
        assertTrue(text.contains("• 5 register entries"))
        assertTrue(text.contains("• 1 staff payments and advances"))
        assertTrue(text.contains("ALL data"))
    }

    @Test fun resultTextMatchesWhatWasRestored() {
        val v1 = BackupMessages.resultText(RestoreSummary(1, 3, 1, 0, attendanceOnly = true))
        assertTrue(v1.contains("The Register, the item list and the bills were left as they were"))
        val v2 = BackupMessages.resultText(RestoreSummary(1, 3, 1, 2, parties = 2, registerEntries = 5))
        assertTrue(v2.contains("2 customers and suppliers with 5 register entries"))
        assertTrue(v2.contains("2 days have a wage entry"))
    }
}
