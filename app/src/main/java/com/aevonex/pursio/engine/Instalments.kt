package com.aevonex.pursio.engine

import kotlin.math.pow
import kotlin.math.roundToLong

/** Estimates for EMI, DPS and FDR schedules. Banks differ in how they compound, so these are estimates the user can compare with the bank's own sheet. */
object Instalments {
    /** What is still to pay on an EMI. */
    fun remaining(amountMinor: Long, months: Int, paid: Int): Long = amountMinor * (months - paid).coerceAtLeast(0)
    fun totalPayable(amountMinor: Long, months: Int): Long = amountMinor * months

    /** Value of a monthly deposit scheme at the end: each deposit earns the yearly rate, compounded monthly, from the day it goes in. */
    fun dpsMaturity(monthlyMinor: Long, months: Int, rateBp: Int): Long {
        if (months <= 0) return 0
        val i = rateBp / 10_000.0 / 12.0
        if (i == 0.0) return monthlyMinor * months
        return (monthlyMinor * ((1 + i).pow(months) - 1) / i * (1 + i)).roundToLong()
    }

    /** Value of a term deposit at the end, compounded every three months. */
    fun fdrMaturity(principalMinor: Long, months: Int, rateBp: Int): Long {
        if (months <= 0) return principalMinor
        val q = rateBp / 10_000.0 / 4.0
        return (principalMinor * (1 + q).pow(months / 3.0)).roundToLong()
    }

    fun isComplete(kind: String, months: Int, paid: Int, startAt: Long, now: Long): Boolean =
        if (kind == "fdr") now >= java.time.Instant.ofEpochMilli(startAt).atZone(java.time.ZoneId.systemDefault()).plusMonths(months.toLong()).toInstant().toEpochMilli() else paid >= months
}

/** Converts between currencies with rates the user typed in. A rate is how many home-currency units one foreign unit is worth. */
object Rates {
    fun parse(json: String): Map<String, Double> = runCatching {
        val o = org.json.JSONObject(json); o.keys().asSequence().associateWith { o.getDouble(it) }
    }.getOrDefault(emptyMap())
    fun toJson(m: Map<String, Double>): String = org.json.JSONObject(m as Map<*, *>).toString()

    /** Returns null when no rate is known for [from]. */
    fun convert(minor: Long, from: String, home: String, fromDigits: Int, homeDigits: Int, rates: Map<String, Double>): Long? {
        if (from == home) return minor
        val r = rates[from] ?: return null
        return (minor / 10.0.pow(fromDigits) * r * 10.0.pow(homeDigits)).roundToLong()
    }
}
