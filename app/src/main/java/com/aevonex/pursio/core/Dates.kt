package com.aevonex.pursio.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.YearMonth

object Dates {
    val zone: ZoneId get() = ZoneId.systemDefault()
    fun today(): LocalDate = LocalDate.now(zone)
    fun startOfDay(d: LocalDate): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()
    fun startOfMonth(ym: YearMonth): Long = startOfDay(ym.atDay(1))
    fun endOfMonth(ym: YearMonth): Long = startOfDay(ym.plusMonths(1).atDay(1))
    fun toDate(millis: Long): LocalDate = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    /** The date picker works in UTC midnights; these two convert to and from the local day. */
    fun toPickerMillis(millis: Long): Long = toDate(millis).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
    fun fromPickerMillis(utcMidnight: Long): Long = startOfDay(java.time.Instant.ofEpochMilli(utcMidnight).atZone(java.time.ZoneOffset.UTC).toLocalDate()) + 12 * 3_600_000L
    /** "Today, 2:35 PM", "Yesterday, 9:05 AM" or "12 Dec, 4:10 PM". The time is left out when only a date was recorded. */
    fun label(millis: Long): String {
        val z = java.time.Instant.ofEpochMilli(millis).atZone(zone); val d = z.toLocalDate()
        val day = when (d) { today() -> "Today"; today().minusDays(1) -> "Yesterday"; else -> d.format(java.time.format.DateTimeFormatter.ofPattern(if (d.year == today().year) "d MMM" else "d MMM yyyy")) }
        return if (hasTime(millis)) day + ", " + z.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("h:mm a")) else day
    }
    fun hasTime(millis: Long): Boolean = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalTime().let { it.hour != 0 || it.minute != 0 || it.second != 0 }
    fun ymKey(d: LocalDate): Int = d.year * 100 + d.monthValue
    fun ordinal(n: Int): String = n.toString() + when { n % 100 in 11..13 -> "th"; n % 10 == 1 -> "st"; n % 10 == 2 -> "nd"; n % 10 == 3 -> "rd"; else -> "th" }
}
