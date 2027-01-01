package com.aevonex.pursio.engine

import java.time.LocalDateTime

/** The short line above your name on Home: it fits the time of day and changes daily. */
object Greeting {
    val morning = listOf("Rise and save", "Morning, money boss", "Fresh day, full pouch")
    val afternoon = listOf("How's the pouch?", "Still on budget?", "Snack check")
    val evening = listOf("Tally time", "Count the coins", "How did we do?")
    val night = listOf("Night owl spending?", "The cart can wait", "Sleep on it first")

    fun of(now: LocalDateTime): String {
        val lines = when (now.hour) { in 5..11 -> morning; in 12..16 -> afternoon; in 17..21 -> evening; else -> night }
        // The small hours still belong to the night that began the evening before.
        val day = now.toLocalDate().toEpochDay() - if (now.hour < 5) 1 else 0
        return lines[Math.floorMod(day, lines.size.toLong()).toInt()]
    }
}
