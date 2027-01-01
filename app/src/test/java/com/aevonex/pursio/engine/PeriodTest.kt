package com.aevonex.pursio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodTest {
    @Test fun startsOnTheFirstByDefault() {
        val p = Period.of(LocalDate.of(2027, 2, 14), 1)
        assertEquals(LocalDate.of(2027, 2, 1), p.start)
        assertEquals(28, p.days)
        assertEquals(14, p.dayOf(LocalDate.of(2027, 2, 14)))
    }

    @Test fun salaryDayReachesBackIntoTheMonthBefore() {
        val p = Period.of(LocalDate.of(2027, 1, 10), 25)
        assertEquals(LocalDate.of(2026, 12, 25), p.start)
        assertEquals(31, p.days)
        assertEquals(17, p.dayOf(LocalDate.of(2027, 1, 10)))
        assertTrue(LocalDate.of(2027, 1, 24) in p)
        assertFalse(LocalDate.of(2027, 1, 25) in p)
        assertEquals(LocalDate.of(2026, 11, 25), p.previous().start)
    }
}

class FlexibleLimitTest {
    @Test fun anEmptiedBudgetLeavesNothingWhateverYesterdayAllowed() {
        val plan = BudgetEngine.plan(30_000, 30_000, 0, 10, 31)
        assertEquals(0L, BudgetEngine.flexibleLimit(1_000, plan))
    }

    @Test fun otherwiseItStaysCloseToYesterday() {
        val plan = BudgetEngine.plan(31_000, 0, 0, 1, 31)
        assertEquals(600L, BudgetEngine.flexibleLimit(500, plan))
    }
}
