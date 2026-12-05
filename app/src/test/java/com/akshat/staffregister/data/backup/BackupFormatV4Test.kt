package com.akshat.staffregister.data.backup

import com.akshat.staffregister.data.local.BillLineEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Backup format 4 (bills, Phase B2) and reading format 3 files made before it. */
class BackupFormatV4Test {

    /** What the B1 app (format 3) wrote: no bill arrays or counts. */
    private fun asVersion3File(s: BackupSnapshot): String {
        val json = JSONObject(BackupCodec.encode(s))
        json.put("formatVersion", 3)
        json.remove("bills")
        json.remove("billLines")
        json.getJSONObject("counts").remove("bills")
        json.getJSONObject("counts").remove("billLines")
        return json.toString()
    }

    private fun errors(s: BackupSnapshot) = BackupValidator.structuralErrors(s)

    private fun withBill(s: BackupSnapshot, index: Int, change: (com.akshat.staffregister.data.local.BillEntity) -> com.akshat.staffregister.data.local.BillEntity) =
        s.copy(bills = s.bills.toMutableList().also { it[index] = change(it[index]) })

    private fun withLine(s: BackupSnapshot, index: Int, change: (BillLineEntity) -> BillLineEntity) =
        s.copy(billLines = s.billLines.toMutableList().also { it[index] = change(it[index]) })

    @Test fun newBackupsCarryBillCounts() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithBills()))
        assertEquals(BackupCodec.FORMAT_VERSION, json.getInt("formatVersion"))
        assertEquals(2, json.getJSONObject("counts").getInt("bills"))
        assertEquals(3, json.getJSONObject("counts").getInt("billLines"))
    }

    @Test fun billsRoundTripKeepingEveryFieldIncludingNulls() {
        val original = sampleSnapshotWithBills()
        val decoded = BackupCodec.decode(BackupCodec.encode(original))
        assertEquals(original, decoded)
        assertTrue(decoded.hasBills)
        assertTrue(errors(decoded).isEmpty())
    }

    @Test fun version3FileStillDecodesWithoutBills() {
        val decoded = BackupCodec.decode(asVersion3File(sampleSnapshotWithBills()))
        assertEquals(3, decoded.formatVersion)
        assertFalse(decoded.hasBills)
        assertTrue(decoded.hasCatalogue)
        assertTrue(decoded.bills.isEmpty())
        assertEquals(sampleSnapshotWithCatalogue().copy(formatVersion = 3), decoded)
        assertTrue(errors(decoded).isEmpty())
    }

    @Test fun version4FileWithoutBillsOrWithAMissingLineIsRejected() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithBills()))
        json.remove("billLines")
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }

        val short = JSONObject(BackupCodec.encode(sampleSnapshotWithBills()))
        short.getJSONArray("billLines").remove(0)
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(short.toString()) }
    }

    @Test fun unknownPaymentModeOrStatusIsRejected() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithBills()))
        json.getJSONArray("bills").getJSONObject(0).put("paidMode", "CHEQUE")
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    @Test fun billNumbersAndIdsMustBeUnique() {
        val s = sampleSnapshotWithBills()
        assertTrue(errors(withBill(s, 1) { it.copy(billNumber = 1) }).contains("two bills with the same number"))
        assertTrue(errors(withBill(s, 1) { it.copy(id = "b1") }).contains("duplicate bill ids"))
        assertTrue(errors(withLine(s, 1) { it.copy(id = "l1") }).contains("duplicate bill line ids"))
        assertTrue(errors(withBill(s, 0) { it.copy(billNumber = 0) }).contains("a bill has no number"))
    }

    @Test fun linksMustPointToRecordsInTheFile() {
        val s = sampleSnapshotWithBills()
        assertTrue(errors(withBill(s, 0) { it.copy(partyId = "nobody") }).contains("a bill points to a missing party"))
        assertTrue(errors(withLine(s, 0) { it.copy(itemId = "gone") }).contains("a bill line points to a missing item"))
        assertTrue(errors(withLine(s, 0) { it.copy(billId = "gone") }).contains("a bill line points to a missing bill"))
        assertTrue(errors(withBill(s, 0) { it.copy(billDate = "5/12/2026") }).contains("a bill has an invalid date"))
    }

    @Test fun totalsMustAddUp() {
        val s = sampleSnapshotWithBills()
        assertTrue(errors(withBill(s, 0) { it.copy(totalPaise = 125_000, paidPaise = 125_000) })
            .contains("a bill's total does not add up"))
        assertTrue(errors(withBill(s, 0) { it.copy(paidPaise = 100_000) }).contains("a bill's payment does not match its total"))
        assertTrue(errors(withBill(s, 0) { it.copy(paidMode = null) }).contains("a bill's payment mode is missing"))
        assertTrue(errors(withLine(s, 0) { it.copy(amountPaise = 11_000) }).contains("a bill's lines do not add up to its subtotal"))
        assertTrue(errors(withLine(s, 0) { it.copy(quantityMilli = 0) }).contains("a bill line has no name, quantity or amount"))
    }

    @Test fun billsCountTowardsTheEmptyBackupCheck() {
        val s = sampleSnapshotWithBills()
        assertEquals(sampleSnapshotWithCatalogue().rowCount + 5, s.rowCount)
    }

    // ----- restore dialog wording -----

    @Test fun version4ConfirmationListsBillsAndReplacesEverything() {
        val text = BackupMessages.confirmBody(sampleSnapshotWithBills())
        assertTrue(text.contains("• 2 bills"))
        assertTrue(text.contains("ALL data"))
    }

    @Test fun version3ConfirmationSaysTheBillsAreKept() {
        val text = BackupMessages.confirmBody(BackupCodec.decode(asVersion3File(sampleSnapshotWithBills())))
        assertTrue(text.contains("made before bills existed"))
        assertTrue(text.contains("The bills are not changed"))
        assertTrue(text.contains("• 4 items in the price list"))
        assertFalse(text.contains("bills\n"))
        assertFalse(text.contains("ALL data"))
    }

    @Test fun resultTextCountsTheBills() {
        val full = BackupMessages.resultText(RestoreSummary(1, 3, 1, 0, parties = 2, registerEntries = 5, items = 4, bills = 2))
        assertTrue(full.contains("5 register entries, 4 items and 2 bills."))
    }
}
