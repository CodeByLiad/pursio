package com.aevonex.pursio.engine

import com.aevonex.pursio.data.AccountE
import com.aevonex.pursio.data.TxnE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeMoneyTest {
    private val accounts = listOf(AccountE("b", "Bank", "bank", "BDT", 0), AccountE("d", "Dollar", "bank", "USD", 0))
    private fun spend(account: String, minor: Long) = TxnE(accountId = account, kind = "expense", amountMinor = minor, categoryId = null, merchant = "x", occurredAt = 0)

    @Test fun foreignSpendingIsConvertedBeforeItIsAdded() {
        val t = listOf(spend("b", 10_000), spend("d", 1_000))
        assertEquals(130_000L, inHome(t, accounts, "BDT", mapOf("USD" to 120.0)).sumOf { it.amountMinor })
    }

    @Test fun withoutARateItIsLeftOutRatherThanCountedAsHomeMoney() {
        assertEquals(10_000L, inHome(listOf(spend("b", 10_000), spend("d", 1_000)), accounts, "BDT", emptyMap()).sumOf { it.amountMinor })
    }

    @Test fun exchangeWorksBothWays() {
        val rates = mapOf("USD" to 120.0)
        assertEquals(1_000L, exchange(120_000, "BDT", "USD", "BDT", rates))
        assertNull(exchange(100, "EUR", "BDT", "BDT", rates))
    }
}
