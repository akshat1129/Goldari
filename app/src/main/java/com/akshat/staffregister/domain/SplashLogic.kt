package com.akshat.staffregister.domain

import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random

enum class SplashMode { FULL, SHORT }

object SplashPolicy {
    private const val LONG_GAP_MS = 4 * 3_600_000L

    /**
     * The full entrance animation plays on the first open of a day, or after a long gap.
     * Otherwise only a very short greeting fade is shown, so a daily-use app stays quick.
     */
    fun mode(nowMillis: Long, lastShownAt: Long, zone: ZoneId = ZoneId.systemDefault()): SplashMode {
        if (lastShownAt <= 0) return SplashMode.FULL
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val lastDay = Instant.ofEpochMilli(lastShownAt).atZone(zone).toLocalDate()
        val sameDay = today == lastDay
        return if (!sameDay || nowMillis - lastShownAt >= LONG_GAP_MS) SplashMode.FULL else SplashMode.SHORT
    }
}

object Greetings {
    fun salutation(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..23 -> "Good evening"
        else -> "Hello"
    }

    /** e.g. "Good morning, Amit", "Welcome back, Amit", or without the name when none is set. */
    fun title(hour: Int, name: String, random: Random): String {
        val n = name.trim()
        val options = if (n.isEmpty()) {
            listOf(salutation(hour), "Welcome back", "Hello")
        } else {
            listOf("${salutation(hour)}, $n", "Welcome back, $n", "Hello, $n")
        }
        return options[random.nextInt(options.size)]
    }

    val subtitles = listOf(
        "Let's get today's register done",
        "Ready when you are",
        "Everything in one place",
        "Keep it simple today",
        "Have a great day"
    )

    fun subtitle(random: Random): String = subtitles[random.nextInt(subtitles.size)]
}
