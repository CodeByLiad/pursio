package com.aevonex.pursio.engine

import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.data.TxnE
import com.aevonex.pursio.data.newId
import java.time.LocalDate
import java.time.YearMonth

/**
 * Money set aside for a goal is an ordinary transfer row whose id names the goal: "goal:<goalId>:<random>".
 * It leaves the account without counting as spending, and needs no new database column, so backups carry it as they are.
 */
object GoalStamps {
    private const val PREFIX = "goal:"
    fun newTxnId(goalId: String) = "$PREFIX$goalId:${newId()}"
    fun prefix(goalId: String) = "$PREFIX$goalId:"
    fun isGoalTxn(id: String) = id.startsWith(PREFIX)
    fun goalId(txnId: String): String? = if (isGoalTxn(txnId)) txnId.removePrefix(PREFIX).substringBeforeLast(':') else null

    /** What accounts have actually paid into these rows, less what was taken back. */
    fun moved(txns: List<TxnE>): Long = txns.sumOf { when (it.kind) { "transfer_out" -> it.amountMinor; "transfer_in" -> -it.amountMinor; else -> 0L } }

    /** One stamp for each day money was added. */
    fun days(txns: List<TxnE>): Set<LocalDate> = txns.filter { it.kind == "transfer_out" }.map { Dates.toDate(it.occurredAt) }.toSet()

    /** Whole percent, never shown as 100 until the target is really met. */
    fun percent(saved: Long, target: Long): Int = if (target <= 0) 0 else if (saved >= target) 100 else (saved * 100.0 / target).toInt().coerceIn(0, 99)

    fun reaches(before: Long, after: Long, target: Long) = target > 0 && before < target && after >= target

    /** A kind line that changes from day to day. A missed day is never mentioned. */
    fun cheer(days: Set<LocalDate>, percent: Int, today: LocalDate): String {
        val month = days.count { YearMonth.from(it) == YearMonth.from(today) }
        val best = days.filter { YearMonth.from(it) != YearMonth.from(today) }.groupBy { YearMonth.from(it) }.maxOfOrNull { it.value.size } ?: 0
        val lines = buildList {
            if (days.isEmpty()) add("Your first stamp is one tap away. Any amount counts.")
            if (percent >= 90) add("So close! The finish line is right there.")
            if (percent in 50..89) add("Past halfway. You are doing this.")
            if (month > best && best > 0) add("$month ${stamps(month)} this month, your best yet. Fancy one more?")
            if (month > 0) add("$month ${stamps(month)} this month. Nicely done.")
            if (today in days) add("Today is stamped. See you next time.")
            add("Small amounts add up. Every bit counts.")
            add("Future you says thank you.")
        }
        return lines[Math.floorMod(today.toEpochDay(), lines.size.toLong()).toInt()]
    }

    private fun stamps(n: Int) = if (n == 1) "stamp" else "stamps"
}
