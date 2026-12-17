package com.jinatra.pursio.engine

import org.junit.Assert.*
import org.junit.Test

class InstalmentsTest {
    @Test fun emiRemainingFallsAsPaymentsAreMade() {
        assertEquals(10_000L * 12, Instalments.totalPayable(10_000, 12))
        assertEquals(10_000L * 9, Instalments.remaining(10_000, 12, 3))
        assertEquals(0L, Instalments.remaining(10_000, 12, 14))
    }
    @Test fun dpsWithoutInterestIsJustTheDeposits() = assertEquals(60_000L, Instalments.dpsMaturity(10_000, 6, 0))
    @Test fun dpsWithInterestBeatsTheDeposits() {
        val v = Instalments.dpsMaturity(1_000_000, 60, 700)   // 10,000 a month for five years at 7 percent
        assertTrue(v > 60_000_000L); assertTrue(v < 75_000_000L)
    }
    @Test fun fdrGrowsQuarterly() {
        assertEquals(1_000_000L, Instalments.fdrMaturity(1_000_000, 12, 0))
        assertEquals(1_082_432L, Instalments.fdrMaturity(1_000_000, 12, 800))   // 8 percent for a year, compounded every three months
    }
    @Test fun completionFollowsPaymentsOrTheTerm() {
        assertTrue(Instalments.isComplete("emi", 12, 12, 0, 0)); assertFalse(Instalments.isComplete("emi", 12, 11, 0, 0))
        assertTrue(Instalments.isComplete("fdr", 12, 0, 0, System.currentTimeMillis()))
        assertFalse(Instalments.isComplete("fdr", 12, 0, System.currentTimeMillis(), System.currentTimeMillis()))
    }
    @Test fun ratesConvertAndMissingRatesAreNull() {
        val r = mapOf("USD" to 122.5)
        assertEquals(12_250L, Rates.convert(100, "USD", "BDT", 2, 2, r))
        assertNull(Rates.convert(100, "EUR", "BDT", 2, 2, r))
        assertEquals(500L, Rates.convert(500, "BDT", "BDT", 2, 2, r))
        assertEquals(mapOf("USD" to 122.5), Rates.parse(Rates.toJson(r)))
    }
}
