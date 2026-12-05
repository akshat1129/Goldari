package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.PaymentMode
import com.akshat.staffregister.domain.model.PricingUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase B3: the printed bill's header and footer, the test page, gallery names and ESC/POS bytes. */
class BillPrintTest {

    private val shop = ShopDetails(
        name = "Sharma General Store",
        address = "12 Station Road, Old Market, Raipur",
        phone = "98765 43210",
        footer = "Thank you, visit again"
    )

    private fun line(name: String, unit: PricingUnit, rate: Long, q: Long, label: String? = null): CartLine =
        BillMath.buildLine(LineInput("x", name, unit, label, rate, false, q, null)).first!!

    private val doc = BillDoc(
        number = 128,
        date = "2026-12-05",
        time = "4:32 PM",
        customerName = "Ramesh Kumar",
        lines = listOf(
            line("Sugar (loose)", PricingUnit.KG, 4_400, 2_500),
            line("Rice 25 kg bag", PricingUnit.PACK, 115_000, 1_000, "bag")
        ),
        totals = BillTotals(126_000, 1_000, 0, 125_000),
        paidMode = PaymentMode.CASH,
        paidPaise = 125_000,
        cancelled = false
    )

    /** Every line fits the paper: large lines count double. */
    private fun assertFits(lines: List<PrintLine>, width: Int) = lines.forEach {
        val used = if (it.style == PrintStyle.LARGE) it.text.length * 2 else it.text.length
        assertTrue("'${it.text}' is too wide", used <= width)
    }

    // ----- shop details -----

    @Test fun shopDetailsAreTidied() {
        val messy = ShopDetails(" Sharma \n Store ", "  12   Station Road ", " 98765  43210 ", "  ")
        assertEquals(ShopDetails("Sharma Store", "12 Station Road", "98765 43210", ""), messy.tidy())
        assertTrue(ShopDetails(" ", "", "\n", "").isEmpty)
        assertEquals(ShopDetails.MAX_NAME, ShopDetails(name = "x".repeat(100)).tidy().name.length)
    }

    @Test fun billCarriesTheShopHeaderAndFooter() {
        val lines = BillLayout.lines(doc, shop, 32) { "Sat, 5 Dec 2026" }
        assertFits(lines, 32)
        // The name in large letters, wrapped to 16 and centred; then address, phone and a rule.
        assertEquals(PrintStyle.LARGE, lines[0].style)
        assertEquals(" SHARMA GENERAL", lines[0].text)
        assertEquals("     STORE", lines[1].text)
        assertEquals("12 Station Road, Old Market,", lines[2].text.trim())
        assertEquals("Raipur", lines[3].text.trim())
        assertEquals("Phone: 98765 43210", lines[4].text.trim())
        assertEquals(PrintStyle.RULE, lines[5].style)
        assertTrue(lines[6].text.startsWith("Bill #128"))
        // The footer after a rule, last.
        assertEquals("Thank you, visit again", lines.last().text.trim())
        assertEquals(PrintStyle.RULE, lines[lines.size - 2].style)
        // The total is large.
        val total = lines.single { it.text.startsWith("TOTAL") }
        assertEquals(PrintStyle.LARGE, total.style)
        assertEquals("TOTAL     ₹1,250", total.text)
    }

    @Test fun withoutShopDetailsTheBillStartsAtItsNumber() {
        assertTrue(BillLayout.lines(doc, null) { "d" }[0].text.startsWith("Bill #128"))
        assertTrue(BillLayout.lines(doc, ShopDetails()) { "d" }[0].text.startsWith("Bill #128"))
        // Only a footer: no header rule.
        val footerOnly = BillLayout.lines(doc, ShopDetails(footer = "Thanks")) { "d" }
        assertTrue(footerOnly[0].text.startsWith("Bill #128"))
        assertEquals("Thanks", footerOnly.last().text.trim())
    }

    @Test fun eightyMillimetrePaperUsesFortyEightCharacters() {
        val lines = BillLayout.lines(doc, shop, PaperWidth.MM80.columns) { "Sat, 5 Dec 2026" }
        assertFits(lines, 48)
        assertEquals(48, lines.first { it.style == PrintStyle.RULE }.text.length)
        assertEquals("SHARMA GENERAL STORE", lines[0].text.trim())
        assertEquals(48, lines.single { it.text.startsWith("Bill #") }.text.length)
    }

    @Test fun aTotalTooWideForLargeLettersGoesOnTwoLines() {
        val big = doc.copy(totals = BillTotals(1_234_567_800, 0, 0, 1_234_567_800))
        val totals = BillLayout.lines(big, null) { "d" }.filter { it.style == PrintStyle.LARGE }
        assertEquals(listOf("TOTAL", "    ₹1,23,45,678"), totals.map { it.text })
    }

    @Test fun cancelledBillsAreMarkedAfterTheHeader() {
        val lines = BillLayout.lines(doc.copy(cancelled = true), shop) { "d" }
        val i = lines.indexOfFirst { it.text.contains("CANCELLED") }
        assertEquals(PrintStyle.BOLD, lines[i].style)
        assertEquals(PrintStyle.RULE, lines[i - 1].style)
    }

    @Test fun testPageFitsBothPapers() {
        PaperWidth.entries.forEach { paper ->
            val page = BillPrint.testPage(shop, paper)
            assertFits(page, paper.columns)
            assertTrue(page.any { it.text.contains("${paper.mm} mm paper, ${paper.columns} characters") })
            assertTrue(page.any { it.text == "1234567890".repeat(5).take(paper.columns) })
            assertTrue(page.any { it.text.contains("₹1,234.50") })
            assertTrue(page.any { it.style == PrintStyle.BOLD })
        }
        assertFits(BillPrint.testPage(null, PaperWidth.MM58), 32)
    }

    // ----- gallery names -----

    @Test fun galleryFolderNamesAreSafe() {
        assertEquals("Shop Bills", BillImageNames.folder(""))
        assertEquals("Shop Bills", BillImageNames.folder("  ../ "))
        assertEquals("My Bills 2026", BillImageNames.folder(" My/Bills:2026 "))
        assertEquals("A B", BillImageNames.folder("A*?\"<>|B"))
        assertEquals(BillImageNames.MAX_FOLDER, BillImageNames.folder("x".repeat(80)).length)
        assertEquals("Pictures/Shop Bills/2026-12-05/", BillImageNames.relativeDir("Shop Bills", "2026-12-05"))
        assertEquals("Bill-128.png", BillImageNames.fileName(128))
    }

    // ----- ESC/POS -----

    @Test fun greyLevelsBecomeDots() {
        val img = MonoImage.fromGrey(3, 1, intArrayOf(0, 159, 160))
        assertTrue(img[0, 0]); assertTrue(img[1, 0]); assertFalse(img[2, 0])
    }

    @Test fun rasterCommandPacksEightDotsAByteLeftmostFirst() {
        // 10 dots wide: 2 bytes a row. Row 0: dots 0 and 9; row 1: dot 7.
        val black = BooleanArray(20)
        black[0] = true; black[9] = true; black[10 + 7] = true
        val bands = EscPos.raster(MonoImage(10, 2, black))
        assertEquals(1, bands.size)
        assertArrayEquals(
            byteArrayOf(0x1D, 0x76, 0x30, 0, 2, 0, 2, 0, 0x80.toByte(), 0x40, 0x01, 0x00),
            bands[0]
        )
    }

    @Test fun tallPicturesAreSentInBands() {
        val img = MonoImage(384, 200, BooleanArray(384 * 200) { true })
        val bands = EscPos.raster(img, bandRows = 96)
        assertEquals(listOf(96, 96, 8), bands.map { (it[6].toInt() and 0xFF) or ((it[7].toInt() and 0xFF) shl 8) })
        bands.forEach { assertEquals(48, it[4].toInt()) }
        assertEquals(8 + 48 * 96, bands[0].size)
        assertTrue(bands[0].drop(8).all { it == 0xFF.toByte() })
    }

    @Test fun aDocumentResetsPrintsAndFeeds() {
        val doc = EscPos.document(MonoImage(8, 1, BooleanArray(8)), feedLines = 4)
        assertArrayEquals(byteArrayOf(0x1B, 0x40), doc.first())
        assertArrayEquals(byteArrayOf(0x1B, 0x64, 4), doc.last())
        assertEquals(3, doc.size)
    }

    // ----- messages -----

    @Test fun messagesAfterGenerateSayWhatWorked() {
        val ok = BillOutputText.afterGenerate(7, PrintResult.PRINTED, ImageResult.SAVED)
        assertEquals(OutputMessage("Bill #7 saved and printed.", OutputAction.VIEW), ok)
        assertEquals("Bill #7 saved.", BillOutputText.afterGenerate(7, PrintResult.NOT_SET_UP, ImageResult.OFF).text)

        val failed = BillOutputText.afterGenerate(7, PrintResult.FAILED, ImageResult.SAVED)
        assertEquals(OutputAction.RETRY_PRINT, failed.action)
        assertTrue(failed.text.startsWith("Bill #7 saved. It did not print"))

        val noImage = BillOutputText.afterGenerate(7, PrintResult.NOT_SET_UP, ImageResult.FAILED)
        assertEquals(OutputAction.VIEW, noImage.action)
        assertTrue(noImage.text.contains("image could not be saved"))
    }

    @Test fun messagesAfterReprintAndTestPrint() {
        assertEquals(OutputMessage("Bill #7 printed.", null), BillOutputText.afterPrint(7, PrintResult.PRINTED))
        assertEquals("Bill #7 did not print: Bluetooth is off.", BillOutputText.afterPrint(7, PrintResult.BLUETOOTH_OFF).text)
        assertEquals(OutputAction.RETRY_PRINT, BillOutputText.afterPrint(7, PrintResult.FAILED).action)
        assertTrue(BillOutputText.afterPrint(7, PrintResult.NOT_SET_UP).text.contains("Settings, Printer"))
        assertEquals("Sent to the printer. Check the paper.", BillOutputText.testPrint(PrintResult.PRINTED))
        assertTrue(BillOutputText.testPrint(PrintResult.NO_PERMISSION).startsWith("Did not print: allow Nearby devices"))
    }
}
