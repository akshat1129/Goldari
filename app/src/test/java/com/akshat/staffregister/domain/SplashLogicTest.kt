package com.akshat.staffregister.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

class SplashLogicTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        ZonedDateTime.of(2026, 11, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun firstEverLaunchIsFull() =
        assertEquals(SplashMode.FULL, SplashPolicy.mode(at(8, 9), 0, zone))

    @Test fun reopeningSoonAfterIsShort() =
        assertEquals(SplashMode.SHORT, SplashPolicy.mode(at(8, 10), at(8, 9), zone))

    @Test fun firstOpenOfANewDayIsFull() =
        assertEquals(SplashMode.FULL, SplashPolicy.mode(at(9, 8), at(8, 22), zone))

    @Test fun longGapOnTheSameDayIsFull() =
        assertEquals(SplashMode.FULL, SplashPolicy.mode(at(8, 15), at(8, 9), zone))

    @Test fun salutationFollowsTheHour() {
        assertEquals("Hello", Greetings.salutation(2))
        assertEquals("Good morning", Greetings.salutation(5))
        assertEquals("Good morning", Greetings.salutation(11))
        assertEquals("Good afternoon", Greetings.salutation(12))
        assertEquals("Good afternoon", Greetings.salutation(16))
        assertEquals("Good evening", Greetings.salutation(17))
        assertEquals("Good evening", Greetings.salutation(23))
    }

    @Test fun titleUsesTheNameWhenSet() {
        repeat(30) { seed ->
            assertTrue(Greetings.title(9, "  Amit ", Random(seed)).endsWith(", Amit"))
        }
    }

    @Test fun titleWithoutANameHasNoDanglingComma() {
        repeat(30) { seed ->
            assertFalse(Greetings.title(9, "   ", Random(seed)).contains(","))
        }
    }

    @Test fun subtitleIsOneOfTheKnownLines() {
        repeat(30) { seed -> assertTrue(Greetings.subtitle(Random(seed)) in Greetings.subtitles) }
    }
}
