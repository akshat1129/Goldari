package com.akshat.staffregister.data.backup

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCodecTest {

    @Test fun roundTripKeepsEveryFieldIncludingNulls() {
        val original = sampleSnapshot()
        assertEquals(original, BackupCodec.decode(BackupCodec.encode(original)))
    }

    @Test fun emptyDatabaseRoundTrips() {
        val empty = BackupSnapshot(5L, emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        assertEquals(empty, BackupCodec.decode(BackupCodec.encode(empty)))
    }

    @Test fun rejectsTextThatIsNotJson() {
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode("hello") }
    }

    @Test fun rejectsJsonFromAnotherApp() {
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode("""{"app":"other","formatVersion":1}""") }
    }

    @Test fun rejectsBackupFromANewerFormat() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshot())).put("formatVersion", 99)
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    @Test fun rejectsMissingRecords() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshot()))
        json.getJSONArray("ledger").remove(0) // counts no longer match
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    @Test fun rejectsUnknownEnumValues() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshot()))
        json.getJSONArray("ledger").getJSONObject(0).put("type", "BOGUS")
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    @Test fun rejectsTruncatedFile() {
        val text = BackupCodec.encode(sampleSnapshot())
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(text.take(text.length / 2)) }
    }
}
