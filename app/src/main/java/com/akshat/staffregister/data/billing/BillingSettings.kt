package com.akshat.staffregister.data.billing

import android.content.Context
import com.akshat.staffregister.domain.BillImageNames
import com.akshat.staffregister.domain.PaperWidth
import com.akshat.staffregister.domain.ShopDetails
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The printer chosen in Settings: a paired Bluetooth device. */
data class ChosenPrinter(val address: String, val name: String)

/** Shop details, printer and bill-image settings (scope 4.2). App preferences, not the database (scope 13). */
data class BillOutputConfig(
    val shop: ShopDetails = ShopDetails(),
    val printer: ChosenPrinter? = null,
    val paper: PaperWidth = PaperWidth.MM58,
    val saveImages: Boolean = true,
    val folder: String = BillImageNames.DEFAULT_FOLDER,
    /** Android 8 and 9: the storage permission has been asked for once. */
    val storageAsked: Boolean = false
)

class BillingSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("bill_output", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<BillOutputConfig> = _state.asStateFlow()

    private fun read(): BillOutputConfig {
        val address = prefs.getString(PRINTER_ADDRESS, null)
        return BillOutputConfig(
            shop = ShopDetails(
                name = prefs.getString(SHOP_NAME, "").orEmpty(),
                address = prefs.getString(SHOP_ADDRESS, "").orEmpty(),
                phone = prefs.getString(SHOP_PHONE, "").orEmpty(),
                footer = prefs.getString(SHOP_FOOTER, "").orEmpty()
            ),
            printer = address?.let { ChosenPrinter(it, prefs.getString(PRINTER_NAME, null) ?: it) },
            paper = if (prefs.getInt(PAPER_MM, 58) == 80) PaperWidth.MM80 else PaperWidth.MM58,
            saveImages = prefs.getBoolean(SAVE_IMAGES, true),
            folder = BillImageNames.folder(prefs.getString(FOLDER, BillImageNames.DEFAULT_FOLDER).orEmpty()),
            storageAsked = prefs.getBoolean(STORAGE_ASKED, false)
        )
    }

    private fun write(block: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        _state.value = read()
    }

    fun setShop(shop: ShopDetails) = shop.tidy().let { s ->
        write {
            putString(SHOP_NAME, s.name); putString(SHOP_ADDRESS, s.address)
            putString(SHOP_PHONE, s.phone); putString(SHOP_FOOTER, s.footer)
        }
    }

    fun setPrinter(printer: ChosenPrinter?) = write {
        if (printer == null) { remove(PRINTER_ADDRESS); remove(PRINTER_NAME) }
        else { putString(PRINTER_ADDRESS, printer.address); putString(PRINTER_NAME, printer.name) }
    }

    fun setPaper(paper: PaperWidth) = write { putInt(PAPER_MM, paper.mm) }
    fun setSaveImages(on: Boolean) = write { putBoolean(SAVE_IMAGES, on) }
    fun setFolder(name: String) = write { putString(FOLDER, BillImageNames.folder(name)) }
    fun markStorageAsked() = write { putBoolean(STORAGE_ASKED, true) }

    private companion object {
        const val SHOP_NAME = "shop_name"
        const val SHOP_ADDRESS = "shop_address"
        const val SHOP_PHONE = "shop_phone"
        const val SHOP_FOOTER = "shop_footer"
        const val PRINTER_ADDRESS = "printer_address"
        const val PRINTER_NAME = "printer_name"
        const val PAPER_MM = "paper_mm"
        const val SAVE_IMAGES = "save_images"
        const val FOLDER = "image_folder"
        const val STORAGE_ASKED = "storage_asked"
    }
}
