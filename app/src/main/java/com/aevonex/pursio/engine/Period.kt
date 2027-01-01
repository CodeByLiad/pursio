package com.aevonex.pursio.engine

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The budget month. It starts on the 1st, or on salary day for people who count from there. */
data class Period(val start: LocalDate, val startDay: Int) {
    /** The first day of the next period. */
    val end: LocalDate get() = start.plusMonths(1)
    val days: Int get() = ChronoUnit.DAYS.between(start, end).toInt()
    /** 1 on the first day of the period. */
    fun dayOf(date: LocalDate): Int = ChronoUnit.DAYS.between(start, date).toInt() + 1
    operator fun contains(date: LocalDate) = !date.isBefore(start) && date.isBefore(end)
    fun previous() = Period(start.minusMonths(1), startDay)

    companion object {
        /** Days 29 to 31 are not offered: not every month has them. */
        const val LAST_START_DAY = 28
        fun of(date: LocalDate, startDay: Int): Period {
            val day = startDay.coerceIn(1, LAST_START_DAY)
            val month = if (date.dayOfMonth >= day) date else date.minusMonths(1)
            return Period(month.withDayOfMonth(day), day)
        }
    }
}
