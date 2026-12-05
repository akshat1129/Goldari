package com.akshat.staffregister.domain

/** A black-and-white picture, one flag per printer dot, row by row. */
class MonoImage(val width: Int, val height: Int, private val black: BooleanArray) {
    init {
        require(width > 0 && height >= 0 && black.size == width * height) { "size does not match" }
    }

    operator fun get(x: Int, y: Int): Boolean = black[y * width + x]

    companion object {
        /**
         * Grey levels (0 black … 255 white, one per pixel) to dots: darker than [cutoff] prints.
         * A generous cutoff keeps the thin edges of small letters.
         */
        fun fromGrey(width: Int, height: Int, grey: IntArray, cutoff: Int = 160): MonoImage {
            require(grey.size == width * height) { "size does not match" }
            return MonoImage(width, height, BooleanArray(grey.size) { grey[it] < cutoff })
        }
    }
}

/**
 * The few ESC/POS commands a receipt printer needs to print a bill as a picture (scope 10.1):
 * reset, raster image (GS v 0) in bands small enough for cheap printers' buffers, and a paper feed.
 */
object EscPos {
    /** ESC @: reset the printer to its defaults. */
    val INIT: ByteArray = byteArrayOf(0x1B, 0x40)

    /** Rows per raster command; cheap printers drop data from one very tall command. */
    const val BAND_ROWS = 96

    /** ESC d n: feed [lines] text lines, so the end of the bill clears the tear bar. */
    fun feed(lines: Int): ByteArray = byteArrayOf(0x1B, 0x64, lines.coerceIn(0, 255).toByte())

    /** GS v 0 commands for [image], [bandRows] rows each. A set bit is a black dot, leftmost dot first. */
    fun raster(image: MonoImage, bandRows: Int = BAND_ROWS): List<ByteArray> {
        val bytesPerRow = (image.width + 7) / 8
        require(bytesPerRow <= 0xFFFF && bandRows in 1..0xFFFF)
        val bands = mutableListOf<ByteArray>()
        var top = 0
        while (top < image.height) {
            val rows = minOf(bandRows, image.height - top)
            val out = ByteArray(8 + bytesPerRow * rows)
            out[0] = 0x1D; out[1] = 0x76; out[2] = 0x30; out[3] = 0
            out[4] = (bytesPerRow and 0xFF).toByte(); out[5] = (bytesPerRow shr 8).toByte()
            out[6] = (rows and 0xFF).toByte(); out[7] = (rows shr 8).toByte()
            for (r in 0 until rows) {
                val y = top + r
                for (x in 0 until image.width) {
                    if (image[x, y]) {
                        val i = 8 + r * bytesPerRow + x / 8
                        out[i] = (out[i].toInt() or (0x80 ushr (x % 8))).toByte()
                    }
                }
            }
            bands += out
            top += rows
        }
        return bands
    }

    /** Everything sent for one print: reset, the picture, a feed. */
    fun document(image: MonoImage, feedLines: Int = 4): List<ByteArray> =
        listOf(INIT) + raster(image) + listOf(feed(feedLines))
}
