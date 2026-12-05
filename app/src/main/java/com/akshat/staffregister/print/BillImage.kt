package com.akshat.staffregister.print

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.akshat.staffregister.domain.MonoImage
import com.akshat.staffregister.domain.PaperWidth
import com.akshat.staffregister.domain.PrintLine
import com.akshat.staffregister.domain.PrintStyle
import java.io.ByteArrayOutputStream
import kotlin.math.ceil

/**
 * Draws bill lines as a picture (scope 10.1): the printer gets the picture, so the ₹ sign and every
 * letter print even on printers without them. Every character sits in its own fixed-width cell,
 * so columns line up whatever font a character comes from.
 */
object BillImage {
    /**
     * [paper] sets the line width: [PaperWidth.dots] dots at [scale] 1, the printer's own size.
     * [margin] adds white space round the edge (for the gallery image, not the printer).
     */
    fun render(lines: List<PrintLine>, paper: PaperWidth, scale: Int = 1, margin: Boolean = false): Bitmap {
        val cell = (paper.dots / paper.columns) * scale           // 12 dots a character on both papers
        val textWidth = cell * paper.columns
        val pad = if (margin) cell * 2 else 0
        val normal = paintFor(cell, bold = false)
        val bold = paintFor(cell, bold = true)
        val large = paintFor(cell * 2, bold = true)
        val lineHeight = ceil(normal.textSize * 1.3f).toInt()
        val heights = lines.map { if (it.style == PrintStyle.LARGE) lineHeight * 2 else lineHeight }
        val width = textWidth + pad * 2
        val height = heights.sum() + pad * 2 + lineHeight / 2

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val rulePaint = Paint().apply { color = Color.BLACK; strokeWidth = 2f * scale }

        var top = pad.toFloat()
        lines.forEachIndexed { i, line ->
            val h = heights[i]
            when (line.style) {
                PrintStyle.RULE -> {
                    val y = top + h / 2f
                    var x = pad.toFloat()
                    val dash = 6f * scale; val gap = 4f * scale
                    while (x < pad + textWidth) {
                        canvas.drawLine(x, y, minOf(x + dash, (pad + textWidth).toFloat()), y, rulePaint)
                        x += dash + gap
                    }
                }
                else -> {
                    val paint = when (line.style) { PrintStyle.LARGE -> large; PrintStyle.BOLD -> bold; else -> normal }
                    val w = if (line.style == PrintStyle.LARGE) cell * 2 else cell
                    // Baseline near the bottom of the line, leaving room for descenders.
                    val baseline = top + h * 0.78f
                    var col = 0
                    var i2 = 0
                    val text = line.text
                    while (i2 < text.length) {
                        val cp = text.codePointAt(i2)
                        val ch = String(Character.toChars(cp))
                        if (cp != ' '.code) {
                            val x = pad + col * w + (w - paint.measureText(ch)) / 2f
                            canvas.drawText(ch, x, baseline, paint)
                        }
                        col++
                        i2 += Character.charCount(cp)
                    }
                }
            }
            top += h
        }
        return bitmap
    }

    /** A monospace paint whose characters are about [cell] wide. */
    private fun paintFor(cell: Int, bold: Boolean): Paint {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.MONOSPACE
            // The phone's monospace font has no bold of its own, so bold is thickened strokes.
            isFakeBoldText = bold
            textSize = 100f
        }
        val advance = paint.measureText("0").coerceAtLeast(1f)
        paint.textSize = 100f * cell / advance
        return paint
    }

    /** The printer's dots: dark pixels print. */
    fun toMono(bitmap: Bitmap): MonoImage {
        val w = bitmap.width; val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val grey = IntArray(pixels.size) {
            val p = pixels[it]
            ((Color.red(p) * 299 + Color.green(p) * 587 + Color.blue(p) * 114) / 1000)
        }
        return MonoImage.fromGrey(w, h, grey)
    }

    fun png(bitmap: Bitmap): ByteArray =
        ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
