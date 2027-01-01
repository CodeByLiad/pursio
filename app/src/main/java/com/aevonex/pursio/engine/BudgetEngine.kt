package com.aevonex.pursio.engine

import kotlin.math.max
import kotlin.math.min

/**
 * Pure rules engine: deterministic, no Android dependencies, money in minor units.
 * AI may propose changes, but only values that pass these rules are ever applied.
 */
data class Plan(
    val budgetMinor: Long,
    val spentMinor: Long,
    val spentTodayMinor: Long,
    val day: Int,
    val daysInMonth: Int,
    /** Days left including today. */
    val daysToGo: Int,
    val leftMinor: Long,
    /** Limit for today, set at the start of the day from money left before today. */
    val dailyLimitMinor: Long,
    val canSpendTodayMinor: Long,
    /** budget / days in month. */
    val idealDailyMinor: Long,
    /** Spent minus ideal spend so far. Negative means under pace. */
    val paceDeltaMinor: Long,
) {
    val overPace: Boolean get() = paceDeltaMinor > 0
}

object BudgetEngine {
    /** Largest change allowed to the daily limit from one day to the next, after the first plan is approved. */
    const val MAX_DAILY_CHANGE = 0.20

    fun plan(budgetMinor: Long, spentMinor: Long, spentTodayMinor: Long, day: Int, daysInMonth: Int): Plan {
        require(daysInMonth in 28..31 && day in 1..daysInMonth) { "bad day" }
        val toGo = daysInMonth - day + 1
        val before = spentMinor - spentTodayMinor
        val left = budgetMinor - spentMinor
        val limit = max(0L, budgetMinor - before) / toGo
        val canSpend = max(0L, limit - spentTodayMinor)
        val ideal = budgetMinor / daysInMonth
        val idealSoFar = budgetMinor * day / daysInMonth
        return Plan(budgetMinor, spentMinor, spentTodayMinor, day, daysInMonth, toGo, left, limit, canSpend, ideal, spentMinor - idealSoFar)
    }

    /** Keeps an automatic change within +/-20% of the previous limit. */
    fun clampChange(previousMinor: Long, proposedMinor: Long): Long {
        if (previousMinor <= 0) return max(0L, proposedMinor)
        val lo = (previousMinor * (1 - MAX_DAILY_CHANGE)).toLong()
        val hi = (previousMinor * (1 + MAX_DAILY_CHANGE)).toLong()
        return min(max(proposedMinor, lo), hi)
    }

    /**
     * The flexible limit: close to yesterday's, but never more than what is actually left, so a big
     * purchase that empties the budget shows nothing left rather than most of yesterday's figure.
     */
    fun flexibleLimit(previousMinor: Long, plan: Plan): Long =
        min(clampChange(previousMinor, plan.dailyLimitMinor), max(0L, plan.budgetMinor - (plan.spentMinor - plan.spentTodayMinor)))

    /** Splits [amountMinor] over [weights] so the parts always sum to the amount. */
    fun allocate(amountMinor: Long, weights: List<Int>): List<Long> {
        if (weights.isEmpty()) return emptyList()
        val total = weights.sum().toLong()
        if (total <= 0) return weights.map { 0L }.toMutableList().also { it[0] = amountMinor }
        val parts = weights.map { amountMinor * it / total }.toMutableList()
        var rest = amountMinor - parts.sum()
        var i = 0
        while (rest > 0) { parts[i % parts.size] += 1; rest--; i++ }
        return parts
    }

    /** Monthly amount needed to reach a goal by a deadline. Zero when already reached. */
    fun monthlyForGoal(targetMinor: Long, savedMinor: Long, monthsLeft: Int): Long {
        val need = max(0L, targetMinor - savedMinor)
        if (need == 0L) return 0
        val m = max(1, monthsLeft)
        return (need + m - 1) / m
    }
}
