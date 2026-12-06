package com.akshat.staffregister.core

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Work dates are stored as "YYYY-MM-DD" strings so they never shift with time zones. */
object Dates {
    fun today(clock: Clock = Clock.systemDefaultZone()): String = LocalDate.now(clock).toString()

    /** "4:32 PM" from a timestamp, in the phone's time zone. */
    fun timeOfDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))

    fun parse(workDate: String): LocalDate = LocalDate.parse(workDate)

    /** The day of a timestamp as "YYYY-MM-DD", in the phone's time zone. */
    fun dateOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toString()

    /** (startInclusive, endExclusive) as work-date strings for range queries. */
    fun monthBounds(month: YearMonth): Pair<String, String> =
        month.atDay(1).toString() to month.plusMonths(1).atDay(1).toString()

    /** e.g. "Thursday, 5 November 2026" */
    fun display(workDate: String): String =
        parse(workDate).format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault()))

    /** Short enough to stay on one line, e.g. "Thu, 5 Nov 2026" */
    fun compact(workDate: String): String =
        parse(workDate).format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()))

    /** e.g. "5 Nov 2026" */
    fun shortDisplay(workDate: String): String =
        parse(workDate).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))

    /** e.g. "3 Dec", as the paper marks write it */
    fun dayMonth(workDate: String): String =
        parse(workDate).format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

    /** e.g. "November 2026" */
    fun monthLabel(month: YearMonth): String =
        month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))

    fun shift(workDate: String, days: Long): String = parse(workDate).plusDays(days).toString()

    fun daysBetween(fromDate: String, toDate: String): Long =
        ChronoUnit.DAYS.between(parse(fromDate), parse(toDate))
}
