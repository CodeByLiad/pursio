package com.aevonex.pursio.engine

import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.data.AccountE
import com.aevonex.pursio.data.TxnE
import java.time.YearMonth

/** What the accounts held at the end of each recent month, worked back from the entries. */
object History {
    /**
     * Up to [months] months ending with [current], oldest first, starting no earlier than the first entry.
     * [txns] must already be in the home currency and [openings] is the accounts' opening balances in it.
     */
    fun inAccounts(openings: Long, accounts: List<AccountE>, txns: List<TxnE>, current: YearMonth, months: Int = 6): List<Pair<YearMonth, Long>> {
        val ids = accounts.map { it.id }.toSet()
        val mine = txns.filter { it.accountId in ids }
        val first = mine.minOfOrNull { it.occurredAt }?.let { YearMonth.from(Dates.toDate(it)) } ?: return emptyList()
        return (months - 1 downTo 0).map { current.minusMonths(it.toLong()) }.filter { !it.isBefore(first) }.map { m ->
            val end = Dates.endOfMonth(m)
            m to openings + mine.filter { it.occurredAt < end }.sumOf {
                when (it.kind) { "income", "transfer_in" -> it.amountMinor; "expense", "transfer_out" -> -it.amountMinor; else -> 0L }
            }
        }
    }
}
