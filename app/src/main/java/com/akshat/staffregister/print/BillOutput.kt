package com.akshat.staffregister.print

import android.content.Context
import android.graphics.Bitmap
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.data.billing.BillingSettings
import com.akshat.staffregister.data.repository.BillRepository
import com.akshat.staffregister.data.repository.toDoc
import com.akshat.staffregister.domain.BillDoc
import com.akshat.staffregister.domain.BillLayout
import com.akshat.staffregister.domain.BillPrint
import com.akshat.staffregister.domain.EscPos
import com.akshat.staffregister.domain.ImageResult
import com.akshat.staffregister.domain.PaperWidth
import com.akshat.staffregister.domain.PrintLine
import com.akshat.staffregister.domain.PrintResult
import com.akshat.staffregister.data.local.BillEntity
import com.akshat.staffregister.domain.BillImageNames
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.io.File

/** Scale of the gallery and screen image: twice the printer's dots, sharp on a phone screen. */
private const val IMAGE_SCALE = 2

/**
 * What happens to a bill after it is saved (scope 9.1 and 10): its image goes to the gallery and it
 * is printed, if those are set up. Work runs in the app's own scope, so leaving the screen never
 * cuts a print off half way. A failure here never touches the saved bill.
 */
class BillOutput(
    private val context: Context,
    private val bills: BillRepository,
    private val settings: BillingSettings,
    val printer: BluetoothPrinter,
    val gallery: BillGallery
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private suspend fun <T> inBackground(block: suspend () -> T): T = scope.async { block() }.await()

    private suspend fun load(billId: String): Pair<BillEntity, BillDoc>? {
        val bill = bills.getBill(billId) ?: return null
        return bill to bill.toDoc(bills.lines(billId))
    }

    private fun linesFor(doc: BillDoc, paper: PaperWidth) =
        BillLayout.lines(doc, settings.state.value.shop, paper.columns) { Dates.compact(it) }

    /** The bill as an image, as it is saved and shared (always the chosen paper width). */
    fun picture(doc: BillDoc): Bitmap =
        BillImage.render(linesFor(doc, settings.state.value.paper), settings.state.value.paper, IMAGE_SCALE, margin = true)

    /** Right after Generate bill: the image (if saving is on), then the print (if a printer is chosen). */
    suspend fun afterGenerate(billId: String): Pair<PrintResult, ImageResult> = inBackground {
        val image = if (settings.state.value.saveImages) saveNow(billId) else ImageResult.OFF
        printNow(billId) to image
    }

    suspend fun print(billId: String): PrintResult = inBackground { printNow(billId) }

    /** Save image again: saves even when automatic saving is off. */
    suspend fun saveImage(billId: String): ImageResult = inBackground { saveNow(billId) }

    /**
     * After a bill is edited (scope 9.5): its image is drawn again over the old one when image saving
     * is on, or when the bill already has an image. Nothing is printed: the bill screen offers Reprint.
     */
    suspend fun afterEdit(billId: String): ImageResult = inBackground {
        val bill = bills.getBill(billId)
        if (settings.state.value.saveImages || bill?.imagePath != null) saveNow(billId) else ImageResult.OFF
    }

    /** After a bill is cancelled, its image in the gallery (if any) is redrawn marked cancelled. */
    suspend fun afterCancel(billId: String) {
        inBackground {
            val bill = bills.getBill(billId)
            if (bill?.imagePath != null) saveNow(billId)
        }
    }

    suspend fun testPrint(): PrintResult = inBackground {
        val config = settings.state.value
        val chosen = config.printer ?: return@inBackground PrintResult.NOT_SET_UP
        printer.send(chosen, printData(BillPrint.testPage(config.shop, config.paper), config.paper))
    }

    /** A PNG of the bill in the app's cache, for the share sheet. */
    suspend fun shareFile(billId: String): File? = inBackground {
        val (bill, doc) = load(billId) ?: return@inBackground null
        val dir = File(context.cacheDir, "bills").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        File(dir, BillImageNames.fileName(bill.billNumber)).apply { writeBytes(BillImage.png(picture(doc))) }
    }

    private suspend fun printNow(billId: String): PrintResult {
        val config = settings.state.value
        val chosen = config.printer ?: return PrintResult.NOT_SET_UP
        val (_, doc) = load(billId) ?: return PrintResult.FAILED
        return printer.send(chosen, printData(linesFor(doc, config.paper), config.paper))
    }

    private suspend fun saveNow(billId: String): ImageResult {
        val (bill, doc) = load(billId) ?: return ImageResult.FAILED
        val png = withContext(Dispatchers.Default) { BillImage.png(picture(doc)) }
        val (result, uri) = withContext(Dispatchers.IO) {
            gallery.save(png, settings.state.value.folder, bill.billDate, bill.billNumber, bill.imagePath)
        }
        if (uri != null && uri != bill.imagePath) bills.setImagePath(billId, uri)
        return result
    }

    private fun printData(lines: List<PrintLine>, paper: PaperWidth): List<ByteArray> {
        val bitmap = BillImage.render(lines, paper, scale = 1)
        return try {
            EscPos.document(BillImage.toMono(bitmap))
        } finally {
            bitmap.recycle()
        }
    }

    /** Where images of [billDate] go, for messages. */
    fun placeLabel(billDate: String): String = gallery.placeLabel(settings.state.value.folder, billDate)
}
