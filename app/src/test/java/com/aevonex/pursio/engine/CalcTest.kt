package com.aevonex.pursio.engine

import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.data.TxnE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalcTest {
    @Test fun sums() {
        assertEquals(15_550L, Calc.eval("120+35.50", "USD"))
        assertEquals(14_000L, Calc.eval("20+40\u00D73", "USD"))
        assertEquals(3_333L, Calc.eval("100\u00F73", "USD"))
        assertEquals(500L, Calc.eval("10\u22125", "USD"))
        assertEquals(1_200L, Calc.eval("12", "USD"))
        assertEquals(50_000_000L, Calc.eval("500\u00D71,000", "USD"))
    }

    @Test fun unfinishedOrNegativeSumsAreNotAmounts() {
        assertNull(Calc.eval("12+", "USD"))
        assertNull(Calc.eval("5\u221210", "USD"))
        assertNull(Calc.eval("5\u00F70", "USD"))
        assertEquals("12\u00D7", Calc.append("12+", '\u00D7'))
        assertEquals("", Calc.append("", '+'))
    }

    private fun spend(date: LocalDate, minor: Long) = TxnE(accountId = "a", kind = "expense", amountMinor = minor, categoryId = null, merchant = "x", occurredAt = Dates.startOfDay(date) + 3_600_000L)

    @Test fun aRunningMonthIsComparedUpToTheSameDay() {
        val t = listOf(spend(LocalDate.of(2027, 2, 3), 500), spend(LocalDate.of(2027, 1, 2), 800), spend(LocalDate.of(2027, 1, 20), 9_000))
        assertEquals(-300L, Compare.change(t, YearMonth.of(2027, 2), LocalDate.of(2027, 2, 5)))
        assertNull(Compare.change(t, YearMonth.of(2027, 1), LocalDate.of(2027, 2, 5)))
    }
}
