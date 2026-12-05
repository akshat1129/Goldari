package com.akshat.staffregister.data.backup

import com.akshat.staffregister.data.local.ItemCategoryEntity
import com.akshat.staffregister.domain.model.PricingUnit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Backup format 3 (the item list, Phase B1) and reading format 2 files made before it. */
class BackupFormatV3Test {

    /** What the R0–S1 app (format 2) wrote: no item arrays or counts. */
    private fun asVersion2File(s: BackupSnapshot): String {
        val json = JSONObject(BackupCodec.encode(s))
        json.put("formatVersion", 2)
        json.remove("itemCategories")
        json.remove("items")
        json.getJSONObject("counts").remove("itemCategories")
        json.getJSONObject("counts").remove("items")
        return json.toString()
    }

    private fun errors(s: BackupSnapshot) = BackupValidator.structuralErrors(s)

    @Test fun newBackupsCarryItemCounts() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithCatalogue()))
        assertTrue(json.getInt("formatVersion") >= 3)
        assertEquals(2, json.getJSONObject("counts").getInt("itemCategories"))
        assertEquals(4, json.getJSONObject("counts").getInt("items"))
    }

    @Test fun itemListRoundTripKeepsEveryFieldIncludingNulls() {
        val original = sampleSnapshotWithCatalogue()
        val decoded = BackupCodec.decode(BackupCodec.encode(original))
        assertEquals(original, decoded)
        assertTrue(decoded.hasCatalogue)
        assertTrue(errors(decoded).isEmpty())
    }

    @Test fun version2FileStillDecodesWithoutAnItemList() {
        val decoded = BackupCodec.decode(asVersion2File(sampleSnapshotWithRegister()))
        assertEquals(2, decoded.formatVersion)
        assertFalse(decoded.hasCatalogue)
        assertFalse(decoded.isAttendanceOnly)
        assertTrue(decoded.items.isEmpty())
        assertTrue(decoded.itemCategories.isEmpty())
        assertEquals(sampleSnapshotWithRegister().copy(formatVersion = 2), decoded)
        assertTrue(errors(decoded).isEmpty())
    }

    @Test fun version3FileWithoutItemsIsRejected() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithCatalogue()))
        json.remove("items")
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    @Test fun missingItemIsCaughtByCounts() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithCatalogue()))
        json.getJSONArray("items").remove(0)
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    @Test fun unknownPricingUnitIsRejected() {
        val json = JSONObject(BackupCodec.encode(sampleSnapshotWithCatalogue()))
        json.getJSONArray("items").getJSONObject(0).put("pricingUnit", "DOZEN")
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json.toString()) }
    }

    // ----- validator -----

    @Test fun itemPointingToAMissingCategoryIsCaught() {
        val s = sampleSnapshotWithCatalogue()
        val broken = s.copy(itemCategories = s.itemCategories.drop(1))
        assertTrue(errors(broken).contains("an item points to a missing category"))
    }

    @Test fun itemsNeedANameAndAPrice() {
        val s = sampleSnapshotWithCatalogue()
        assertTrue(errors(s.copy(items = s.items.map { it.copy(pricePaise = 0) })).contains("an item has no price"))
        assertTrue(errors(s.copy(items = s.items.map { it.copy(name = " ") })).contains("an item has no name"))
    }

    @Test fun packLabelMustMatchHowTheItemIsPriced() {
        val s = sampleSnapshotWithCatalogue()
        val packWithoutLabel = s.copy(items = s.items.map { if (it.id == "i2") it.copy(packLabel = null) else it })
        val looseWithLabel = s.copy(items = s.items.map { if (it.id == "i1") it.copy(packLabel = "bag") else it })
        val message = "an item's pack label does not match how it is priced"
        assertTrue(errors(packWithoutLabel).contains(message))
        assertTrue(errors(looseWithLabel).contains(message))
        assertEquals(PricingUnit.PACK, s.items.first { it.id == "i2" }.pricingUnit)
    }

    @Test fun duplicateIdsAndCategoryNamesAreCaught() {
        val s = sampleSnapshotWithCatalogue()
        assertTrue(errors(s.copy(items = s.items + s.items.first())).contains("duplicate item ids"))
        val sameName = s.copy(itemCategories = s.itemCategories + ItemCategoryEntity("c3", "grains", 2))
        assertTrue(errors(sameName).contains("two categories with the same name"))
        val sameId = s.copy(itemCategories = s.itemCategories + ItemCategoryEntity("c1", "Spices", 2))
        assertTrue(errors(sameId).contains("duplicate category ids"))
    }

    @Test fun itemsCountTowardsTheEmptyBackupCheck() {
        val empty = BackupSnapshot(1, emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        assertEquals(0, empty.rowCount)
        val s = sampleSnapshotWithCatalogue()
        assertEquals(6, empty.copy(itemCategories = s.itemCategories, items = s.items).rowCount)
    }

    // ----- restore dialog wording -----

    @Test fun version3ConfirmationListsItemsAndReplacesEverything() {
        val text = BackupMessages.confirmBody(sampleSnapshotWithCatalogue())
        assertTrue(text.contains("• 4 items in the price list"))
        assertTrue(text.contains("ALL data"))
    }

    @Test fun version2ConfirmationSaysTheItemListIsKept() {
        val text = BackupMessages.confirmBody(BackupCodec.decode(asVersion2File(sampleSnapshotWithRegister())))
        assertTrue(text.contains("The item list and the bills are not changed"))
        assertTrue(text.contains("• 2 customers and suppliers"))
        assertFalse(text.contains("items in the price list"))
        assertFalse(text.contains("ALL data"))
    }

    @Test fun resultTextSaysWhatHappenedToTheItemList() {
        val kept = BackupMessages.resultText(RestoreSummary(1, 3, 1, 0, parties = 2, registerEntries = 5, catalogueKept = true))
        assertTrue(kept.contains("The item list and the bills were left as they were"))
        val noBills = BackupMessages.resultText(RestoreSummary(1, 3, 1, 0, parties = 2, registerEntries = 5, items = 4, billsKept = true))
        assertTrue(noBills.contains("5 register entries, and 4 items. The bills were left as they were."))
    }
}
