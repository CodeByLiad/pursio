package com.aevonex.pursio.engine

/**
 * Breaks an amount into notes and coins so the pouch can draw it. The picture stays the same
 * size however large the amount is: each value is drawn once, with how many there are.
 */
object Coins {
    val VALUES = longArrayOf(1000, 500, 100, 50, 20, 10, 5, 2, 1)

    data class Split(val stacks: List<Pair<Long, Long>>, val restMinor: Long)

    /** [digits] is the currency's decimal places; anything below one whole unit is returned as [Split.restMinor]. */
    fun split(minor: Long, digits: Int): Split {
        var unit = 1L
        repeat(digits) { unit *= 10 }
        var whole = minor.coerceAtLeast(0) / unit
        val stacks = buildList {
            for (v in VALUES) {
                val n = whole / v
                if (n > 0) add(v to n)
                whole %= v
            }
        }
        return Split(stacks, minor.coerceAtLeast(0) % unit)
    }
}
