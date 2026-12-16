package com.jinatra.pursio.engine

/** Pure maths for shared expenses. Money is minor units; nothing here rounds silently. */
object SplitEngine {
    data class Transfer(val from: String, val to: String, val amountMinor: Long)
    data class Paid(val paidBy: String, val totalMinor: Long)
    data class Owed(val memberId: String, val shareMinor: Long)
    data class Settled(val from: String, val to: String, val amountMinor: Long)

    fun equal(total: Long, ids: List<String>): Map<String, Long> =
        if (ids.isEmpty()) emptyMap() else ids.zip(BudgetEngine.allocate(total, ids.map { 1 })).toMap()

    /** Weights are whole numbers (shares, or percent in hundredths). The parts always add up to [total]. */
    fun byWeights(total: Long, weights: Map<String, Int>): Map<String, Long> {
        val ids = weights.keys.toList()
        return if (ids.isEmpty()) emptyMap() else ids.zip(BudgetEngine.allocate(total, ids.map { weights.getValue(it) })).toMap()
    }

    fun exactIsValid(total: Long, amounts: Map<String, Long>) = amounts.values.all { it >= 0 } && amounts.values.sum() == total

    /** Positive = is owed money, negative = owes money. */
    fun balances(members: List<String>, paid: List<Paid>, owed: List<Owed>, settled: List<Settled>): Map<String, Long> {
        val b = members.associateWith { 0L }.toMutableMap()
        paid.forEach { b[it.paidBy] = (b[it.paidBy] ?: 0) + it.totalMinor }
        owed.forEach { b[it.memberId] = (b[it.memberId] ?: 0) - it.shareMinor }
        settled.forEach {
            b[it.from] = (b[it.from] ?: 0) + it.amountMinor
            b[it.to] = (b[it.to] ?: 0) - it.amountMinor
        }
        return b
    }

    /** Fewest payments that settle everyone (greedy: largest debtor pays largest creditor). */
    fun simplify(balances: Map<String, Long>): List<Transfer> {
        val debtors = balances.filter { it.value < 0 }.map { it.key to -it.value }.sortedByDescending { it.second }.toMutableList()
        val creditors = balances.filter { it.value > 0 }.map { it.key to it.value }.sortedByDescending { it.second }.toMutableList()
        val out = ArrayList<Transfer>()
        var i = 0; var j = 0
        while (i < debtors.size && j < creditors.size) {
            val pay = minOf(debtors[i].second, creditors[j].second)
            if (pay > 0) out += Transfer(debtors[i].first, creditors[j].first, pay)
            debtors[i] = debtors[i].first to debtors[i].second - pay
            creditors[j] = creditors[j].first to creditors[j].second - pay
            if (debtors[i].second == 0L) i++
            if (creditors[j].second == 0L) j++
        }
        return out
    }
}
