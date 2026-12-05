package com.akshat.staffregister.domain

import com.akshat.staffregister.core.formatInrExact

/** The shop's lines on every bill (scope 4.2): name, address and phone at the top, an optional footer. */
data class ShopDetails(
    val name: String = "",
    val address: String = "",
    val phone: String = "",
    val footer: String = ""
) {
    val isEmpty: Boolean get() = name.isBlank() && address.isBlank() && phone.isBlank() && footer.isBlank()

    /** Spaces and line breaks collapsed, each field cut to its longest length. */
    fun tidy(): ShopDetails = ShopDetails(
        name = clean(name, MAX_NAME),
        address = clean(address, MAX_LINE),
        phone = clean(phone, MAX_PHONE),
        footer = clean(footer, MAX_LINE)
    )

    companion object {
        const val MAX_NAME = 40
        const val MAX_LINE = 120
        const val MAX_PHONE = 40

        private fun clean(text: String, max: Int) = text.trim().replace(Regex("\\s+"), " ").take(max).trim()
    }
}

/** The receipt paper (scope 10.1): characters a line and printer dots a line (8 dots per mm, 203 dpi). */
enum class PaperWidth(val mm: Int, val columns: Int, val dots: Int) {
    MM58(58, 32, 384),
    MM80(80, 48, 576)
}

/** How one printed line looks. A large line is double width, so it holds half as many characters. */
enum class PrintStyle { NORMAL, BOLD, LARGE, RULE }

data class PrintLine(val text: String, val style: PrintStyle = PrintStyle.NORMAL)

/** The printed bill, test print and gallery names, as plain lines the image is drawn from. */
object BillPrint {
    fun center(text: String, width: Int): String =
        " ".repeat(((width - text.length) / 2).coerceAtLeast(0)) + text

    /** The shop's name (large), address and phone, then a rule; nothing when no details are set. */
    fun header(shop: ShopDetails?, width: Int): List<PrintLine> {
        if (shop == null) return emptyList()
        val s = shop.tidy()
        val out = mutableListOf<PrintLine>()
        if (s.name.isNotEmpty()) {
            BillLayout.wrap(s.name.uppercase(), width / 2).forEach { out += PrintLine(center(it, width / 2), PrintStyle.LARGE) }
        }
        if (s.address.isNotEmpty()) BillLayout.wrap(s.address, width).forEach { out += PrintLine(center(it, width)) }
        if (s.phone.isNotEmpty()) BillLayout.wrap("Phone: " + s.phone, width).forEach { out += PrintLine(center(it, width)) }
        if (out.isNotEmpty()) out += rule(width)
        return out
    }

    /** A rule, then the footer line centred; nothing without a footer. */
    fun footer(shop: ShopDetails?, width: Int): List<PrintLine> {
        val text = shop?.tidy()?.footer.orEmpty()
        if (text.isEmpty()) return emptyList()
        return listOf(rule(width)) + BillLayout.wrap(text, width).map { PrintLine(center(it, width)) }
    }

    fun rule(width: Int) = PrintLine("-".repeat(width), PrintStyle.RULE)

    /** A short page to check the printer: the shop's header, the line width, the ₹ sign and bold text. */
    fun testPage(shop: ShopDetails?, paper: PaperWidth): List<PrintLine> {
        val w = paper.columns
        val out = mutableListOf<PrintLine>()
        out += header(shop, w)
        out += PrintLine(center("TEST PRINT", w / 2), PrintStyle.LARGE)
        out += PrintLine(center("${paper.mm} mm paper, $w characters", w))
        out += PrintLine("1234567890".repeat(w / 10 + 1).take(w))
        out += BillLayout.spread("Rupee sign", formatInrExact(123_450), w).map { PrintLine(it) }
        out += PrintLine("Bold text", PrintStyle.BOLD)
        out += footer(shop, w)
        out += rule(w)
        BillLayout.wrap("If every line above is complete and clear, the printer is ready.", w).forEach { out += PrintLine(it) }
        return out
    }
}

/** Where bill images go in the gallery (scope 10.3): Pictures/<folder>/<YYYY-MM-DD>/Bill-<n>.png. */
object BillImageNames {
    const val DEFAULT_FOLDER = "Shop Bills"
    const val MAX_FOLDER = 40

    /** A safe folder name: characters a file name cannot hold are dropped; empty gives the default. */
    fun folder(raw: String): String {
        val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
            .trim().replace(Regex("\\s+"), " ").trim('.', ' ').take(MAX_FOLDER).trim()
        return cleaned.ifEmpty { DEFAULT_FOLDER }
    }

    /** The gallery folder of one day, as Android's media store names it (with the closing slash). */
    fun relativeDir(folder: String, billDate: String): String = "Pictures/${folder(folder)}/$billDate/"

    fun fileName(billNumber: Int): String = "Bill-$billNumber.png"
}
