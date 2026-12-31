package com.aevonex.pursio.engine

import com.aevonex.pursio.data.TxnE

/**
 * A bill, EMI or repeating cost that was already set aside, so paying it must not shrink what is left today.
 * New payments carry the "fix:" id; older ones are recognised by the note the app wrote on them.
 */
fun isFixedCost(t: TxnE): Boolean = t.kind == "expense" && (t.id.startsWith("fix:") || t.source == "recurring" ||
    (t.source == "manual" && (t.note == "Bill" || Regex("""Instalment \d+ of \d+""").matches(t.note))))

/** The tag to offer while [query] is typed: one that starts with it, else the closest spelling, else null. */
fun suggestTag(query: String, names: List<String>): String? {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return null
    names.firstOrNull { it.lowercase().startsWith(q) }?.let { return it }
    if (q.length < 3) return null
    val allowed = if (q.length > 4) 2 else 1
    return names.map { n -> n to minOf(typos(q, n.lowercase()), if (typos(q, n.lowercase().take(q.length)) <= 1) 1 else 99) }
        .filter { it.second <= allowed }.minByOrNull { it.second }?.first
}

/** Edit distance, counting two swapped letters as one mistake. */
private fun typos(a: String, b: String): Int {
    val d = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in 0..a.length) d[i][0] = i
    for (j in 0..b.length) d[0][j] = j
    for (i in 1..a.length) for (j in 1..b.length) {
        d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
    }
    return d[a.length][b.length]
}
