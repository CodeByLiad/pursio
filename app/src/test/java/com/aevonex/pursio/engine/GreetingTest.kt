package com.aevonex.pursio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class GreetingTest {
    @Test fun fitsTheTimeOfDayAndChangesDaily() {
        val day = LocalDateTime.of(2027, 1, 2, 8, 0)
        assertTrue(Greeting.of(day) in Greeting.morning)
        assertTrue(Greeting.of(day.withHour(13)) in Greeting.afternoon)
        assertTrue(Greeting.of(day.withHour(18)) in Greeting.evening)
        assertEquals(3, (0L..2L).map { Greeting.of(day.plusDays(it)) }.toSet().size)
    }

    @Test fun oneNightKeepsOneLine() {
        val late = LocalDateTime.of(2027, 1, 2, 23, 0)
        assertEquals(Greeting.of(late), Greeting.of(late.plusHours(3)))
    }
}
