package com.aevonex.pursio.engine

import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.data.TxnE
import java.time.LocalDate
import java.time.YearMonth

/** Spending of one month beside the month before it. */
object Compare {
    /**
     * This month's spending less the month before's. While [month] is still running, both are counted up to
     * today's day, so a week of spending is not set against a whole month. Null with nothing to compare with.
     */
    fun change(txns: List<TxnE>, month: YearMonth, today: LocalDate): Long? {
        val upTo = if (month == YearMonth.from(today)) today.dayOfMonth else 31
        fun spent(m: YearMonth) = txns.filter { t ->
            t.kind == "expense" && Dates.toDate(t.occurredAt).let { YearMonth.from(it) == m && it.dayOfMonth <= upTo }
        }.sumOf { it.amountMinor }
        val before = spent(month.minusMonths(1))
        return if (before == 0L) null else spent(month) - before
    }
}
