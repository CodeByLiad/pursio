package com.jinatra.pursio.core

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
    fun ymKey(d: LocalDate): Int = d.year * 100 + d.monthValue
    fun ordinal(n: Int): String = n.toString() + when { n % 100 in 11..13 -> "th"; n % 10 == 1 -> "st"; n % 10 == 2 -> "nd"; n % 10 == 3 -> "rd"; else -> "th" }
}
