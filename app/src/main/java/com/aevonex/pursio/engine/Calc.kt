package com.aevonex.pursio.engine

import com.aevonex.pursio.core.Money
import kotlin.math.roundToLong

/** The sum in an amount field, such as 120+35.50 or 450×3. × and ÷ are worked out before + and −. */
object Calc {
    const val OPERATORS = "+\u2212\u00D7\u00F7"

    /** Adds [op] to what is typed, replacing an operator already at the end. Nothing is added to an empty field. */
    fun append(text: String, op: Char): String = if (text.isEmpty()) text else text.trimEnd { it in OPERATORS } + op

    /** Null when the text is not a complete sum or an amount in [currency], or the result is below zero. */
    fun eval(text: String, currency: String): Long? {
        if (text.none { it in OPERATORS }) return Money.parse(text, currency)
        var total = 0L
        var term = 0L
        var sign = 1
        var op = '+'
        var from = 0
        for (i in 0..text.length) {
            if (i < text.length && text[i] !in OPERATORS) continue
            val part = text.substring(from, i)
            if (op == '\u00D7' || op == '\u00F7') {
                // The right-hand side of × and ÷ is a plain number, not money.
                val grouped = Regex("\\d{1,3}(,\\d{3})+(\\.\\d+)?").matches(part)
                val n = (if (grouped) part.replace(",", "") else part.replace(',', '.')).toDoubleOrNull() ?: return null
                if (op == '\u00F7' && n == 0.0) return null
                val r = if (op == '\u00D7') term * n else term / n
                if (r > Long.MAX_VALUE / 4) return null
                term = r.roundToLong()
            } else term = Money.parse(part, currency) ?: return null
            if (i == text.length) break
            val next = text[i]
            if (next == '+' || next == '\u2212') { total += sign * term; sign = if (next == '+') 1 else -1 }
            op = next
            from = i + 1
        }
        return (total + sign * term).takeIf { it >= 0 }
    }
}
