package com.akshat.staffregister.core

import java.math.BigDecimal
import kotlin.math.abs

/** Formats paise as INR with Indian digit grouping, e.g. 1250000 -> "₹12,500", -70000 -> "-₹700". */
fun formatInr(paise: Long): String {
    val negative = paise < 0
    val absPaise = abs(paise)
    val rupees = absPaise / 100
    val rem = absPaise % 100
    val fraction = if (rem == 0L) "" else "." + rem.toString().padStart(2, '0')
    return (if (negative) "-" else "") + "₹" + groupIndian(rupees.toString()) + fraction
}

private fun groupIndian(digits: String): String {
    if (digits.length <= 3) return digits
    val lastThree = digits.takeLast(3)
    val rest = digits.dropLast(3)
    val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
    return "$grouped,$lastThree"
}

/** Parses user input like "1,000" or "500.50" into paise. Returns null if invalid. No floating point. */
fun parseRupeesToPaise(input: String): Long? {
    val s = input.trim().replace(",", "")
    if (!Regex("""\d+(\.\d{1,2})?""").matches(s)) return null
    return try {
        BigDecimal(s).movePointRight(2).longValueExact()
    } catch (e: ArithmeticException) {
        null
    }
}

/** Paise -> plain text for an input field, e.g. 50000 -> "500", 50050 -> "500.50". */
fun paiseToInput(paise: Long): String {
    val rupees = paise / 100
    val rem = paise % 100
    return if (rem == 0L) "$rupees" else "$rupees.${rem.toString().padStart(2, '0')}"
}
