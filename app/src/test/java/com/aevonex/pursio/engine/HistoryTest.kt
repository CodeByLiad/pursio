package com.aevonex.pursio.engine

import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.data.AccountE
import com.aevonex.pursio.data.TxnE
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HistoryTest {
    private fun row(date: LocalDate, kind: String, minor: Long) = TxnE(accountId = "a", kind = kind, amountMinor = minor, categoryId = null, merchant = "x", occurredAt = Dates.startOfDay(date) + 3_600_000L)

    @Test fun eachMonthEndsWithWhatHadMovedByThen() {
        val accounts = listOf(AccountE("a", "Bank", "bank", "BDT", 1_000))
        val txns = listOf(row(LocalDate.of(2027, 1, 5), "income", 500), row(LocalDate.of(2027, 2, 5), "expense", 200))
        assertEquals(listOf(YearMonth.of(2027, 1) to 1_500L, YearMonth.of(2027, 2) to 1_300L),
            History.inAccounts(1_000, accounts, txns, YearMonth.of(2027, 2)))
    }

    @Test fun nothingToDrawWithoutEntries() {
        assertEquals(emptyList<Pair<YearMonth, Long>>(), History.inAccounts(1_000, emptyList(), emptyList(), YearMonth.of(2027, 2)))
    }
}
