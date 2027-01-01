package com.aevonex.pursio.engine

import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.AccountE
import com.aevonex.pursio.data.TxnE

/**
 * The same entries with every amount in the home currency, for adding up. An entry from an account with no
 * exchange rate is left out, as Net worth already does, rather than counted as if it were home money.
 * Only totals use these: what is shown on a row, and what is saved, stays in the account's own currency.
 */
fun inHome(txns: List<TxnE>, accounts: List<AccountE>, home: String, rates: Map<String, Double>): List<TxnE> {
    val foreign = accounts.filter { it.currency != home }.associate { it.id to it.currency }
    if (foreign.isEmpty()) return txns
    return txns.mapNotNull { t ->
        val from = foreign[t.accountId] ?: return@mapNotNull t
        Rates.convert(t.amountMinor, from, home, Money.digits(from), Money.digits(home), rates)?.let { t.copy(amountMinor = it) }
    }
}

/** [minor] of [from] expressed in [to], using rates into [home]. Null when a rate is missing. */
fun exchange(minor: Long, from: String, to: String, home: String, rates: Map<String, Double>): Long? {
    if (from == to) return minor
    val inHome = Rates.convert(minor, from, home, Money.digits(from), Money.digits(home), rates) ?: return null
    if (to == home) return inHome
    val r = rates[to]?.takeIf { it > 0 } ?: return null
    return Math.round(inHome / Math.pow(10.0, Money.digits(home).toDouble()) / r * Math.pow(10.0, Money.digits(to).toDouble()))
}
