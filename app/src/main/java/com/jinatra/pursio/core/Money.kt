package com.jinatra.pursio.core

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

/** Money is always minor units (Long). No floating point in money maths. */
object Money {
    fun digits(currency: String): Int = try {
        Currency.getInstance(currency).defaultFractionDigits.coerceAtLeast(0)
    } catch (e: Exception) { 2 }

    /** Familiar signs that Android would otherwise show as the three-letter code on an English phone. */
    private val signs = mapOf(
        "USD" to "$", "EUR" to "\u20AC", "GBP" to "\u00A3", "BDT" to "\u09F3", "INR" to "\u20B9", "PKR" to "Rs ", "NPR" to "Rs ", "LKR" to "Rs ",
        "JPY" to "\u00A5", "CNY" to "\u00A5", "KRW" to "\u20A9", "TRY" to "\u20BA", "RUB" to "\u20BD", "NGN" to "\u20A6", "PHP" to "\u20B1",
        "VND" to "\u20AB", "THB" to "\u0E3F", "ILS" to "\u20AA", "UAH" to "\u20B4", "AED" to "AED ", "SAR" to "SAR ", "MYR" to "RM ", "IDR" to "Rp ",
        "AUD" to "A$", "CAD" to "C$", "NZD" to "NZ$", "SGD" to "S$", "HKD" to "HK$", "ZAR" to "R ", "EGP" to "E\u00A3", "KES" to "KSh ", "BRL" to "R$", "MXN" to "MX$",
    )

    fun symbol(currency: String): String = signs[currency] ?: try {
        Currency.getInstance(currency).getSymbol(Locale.getDefault())
    } catch (e: Exception) { currency }

    private fun pow10(d: Int): Long { var r = 1L; repeat(d) { r *= 10 }; return r }

    /** "$1,234.50" style. Sign is added only when [signed] is true. */
    fun format(minor: Long, currency: String, signed: Boolean = false): String {
        val d = digits(currency)
        val nf = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            minimumFractionDigits = d; maximumFractionDigits = d
        }
        val abs = abs(minor)
        val body = nf.format(abs.toDouble() / pow10(d))
        val sign = when {
            minor < 0 -> "\u2212"
            signed && minor > 0 -> "+"
            else -> ""
        }
        // U+2060 keeps the sign glued to the figure: some scripts (the taka sign) otherwise let a line break fall between them.
        return sign + symbol(currency) + "\u2060" + body
    }

    /** Plain editable text such as "12.50" (no symbol or grouping), for edit fields. */
    fun plain(minor: Long, currency: String): String {
        val d = digits(currency); val a = abs(minor)
        if (d == 0) return a.toString()
        val f = pow10(d)
        return "${a / f}.${(a % f).toString().padStart(d, '0')}"
    }

    /** Parses user input like "12", "12.5", "12,50" into minor units. Null if invalid. */
    fun parse(text: String, currency: String): Long? {
        val d = digits(currency)
        val t = text.trim().replace(" ", "")
        if (t.isEmpty()) return null
        val norm = if (t.contains(',') && !t.contains('.') && !(t.count { it == ',' } == 1 && t.substringAfter(',').length == 3 && d != 3)) t.replace(',', '.') else t.replace(",", "")
        val parts = norm.split('.')
        if (parts.size > 2 || parts[0].any { !it.isDigit() }) return null
        val frac = parts.getOrNull(1) ?: ""
        if (frac.any { !it.isDigit() } || frac.length > d) return null
        val whole = if (parts[0].isEmpty()) 0L else parts[0].toLongOrNull() ?: return null
        val fracMinor = if (d == 0) 0L else frac.padEnd(d, '0').toLongOrNull() ?: 0L
        if (whole > Long.MAX_VALUE / pow10(d) / 2) return null
        return whole * pow10(d) + fracMinor
    }
}
