package com.aevonex.pursio.engine

import com.aevonex.pursio.data.DebtE

/**
 * Money that left or entered an account because of a debt. Like goal money it is a move, not spending or
 * income, so it uses the transfer kinds and changes only the balance. The row id says which debt it belongs to.
 */
object DebtRows {
    private const val PREFIX = "debt:"
    fun prefix(debtId: String) = "$PREFIX$debtId:"
    /** The money that started the debt. */
    fun principalId(debtId: String) = prefix(debtId) + "start"
    fun paymentId(debtId: String, paymentId: String) = prefix(debtId) + paymentId
    fun isDebtTxn(id: String) = id.startsWith(PREFIX)
    fun debtId(txnId: String): String? = if (isDebtTxn(txnId)) txnId.removePrefix(PREFIX).substringBeforeLast(':') else null

    /** Lending takes money out and a repayment brings it back; borrowing is the other way round. */
    fun kind(d: DebtE, payment: Boolean) = if ((d.direction == "lent") != payment) "transfer_out" else "transfer_in"

    fun label(d: DebtE, payment: Boolean) = when {
        d.direction == "lent" -> if (payment) "${d.person} paid you back" else "Lent to ${d.person}"
        else -> if (payment) "Paid back ${d.person}" else "Borrowed from ${d.person}"
    }
}
