package com.aevonex.pursio.engine

import com.aevonex.pursio.core.Money

/** The shape of Pursio's spreadsheet file. Amounts are written as people write them, such as 12.50. */
object Csv {
    const val HEADER = "date,type,amount,currency,account,tag,paid_to,note,source,id"
    /** Up to 0.9.0 the amount column held the smallest unit (1250 for 12.50). Those files still import. */

    fun amount(cell: String, currency: String, header: String): Long? {
        // Only the old header calls the second column "kind"; a spreadsheet may pad or requote it.
        val old = cells(header.removePrefix("\uFEFF")).any { it.trim().equals("kind", true) }
        val minor = if (old) cell.trim().toLongOrNull() else Money.parse(cell, currency)
        return minor?.takeIf { it > 0 }
    }

    /** A cell that starts with = + - @ would run as a formula in a spreadsheet, so it gets a leading apostrophe. */
    fun quote(s: String) = "\"" + (if (s.isNotEmpty() && s[0] in "=+-@\t\r") "'$s" else s).replace("\"", "\"\"") + "\""
    fun unquoteFormula(s: String) = if (s.length > 1 && s[0] == '\'' && s[1] in "=+-@\t\r") s.substring(1) else s

    /** Splits the file into records, keeping line breaks that sit inside quoted cells. */
    fun records(text: String): List<String> {
        val out = ArrayList<String>(); val sb = StringBuilder(); var inQ = false
        for (ch in text) {
            when {
                ch == '"' -> { inQ = !inQ; sb.append(ch) }
                (ch == '\n' || ch == '\r') && !inQ -> { if (sb.isNotEmpty()) { out.add(sb.toString()); sb.clear() } }
                else -> sb.append(ch)
            }
        }
        if (sb.isNotEmpty()) out.add(sb.toString())
        return out
    }

    fun cells(line: String): List<String> {
        val out = ArrayList<String>(); val sb = StringBuilder(); var inQ = false; var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                inQ && ch == '"' && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
                ch == '"' -> inQ = !inQ
                ch == ',' && !inQ -> { out.add(sb.toString()); sb.clear() }
                else -> sb.append(ch)
            }
            i++
        }
        out.add(sb.toString()); return out
    }
}
