package com.jinatra.pursio

import com.jinatra.pursio.core.Money
import com.jinatra.pursio.engine.BudgetEngine
import org.junit.Assert.*
import org.junit.Test

class BudgetEngineTest {
    @Test fun limitSpreadsRemainingMoney() {
        val p = BudgetEngine.plan(55500, 20540, 870, 12, 30)
        assertEquals(19, p.daysToGo)
        assertEquals(34960, p.leftMinor)
        assertEquals((55500 - (20540 - 870)) / 19, p.dailyLimitMinor)
        assertFalse(p.overPace)
    }
    @Test fun overPaceWhenSpendingAheadOfIdeal() {
        val p = BudgetEngine.plan(55500, 43400, 0, 21, 30)
        assertTrue(p.overPace)
        assertEquals(43400 - 55500L * 21 / 30, p.paceDeltaMinor)
    }
    @Test fun neverNegative() {
        val p = BudgetEngine.plan(10000, 20000, 500, 5, 30)
        assertEquals(0, p.dailyLimitMinor); assertEquals(0, p.canSpendTodayMinor)
    }
    @Test fun clampKeepsChangeWithinTwentyPercent() {
        assertEquals(800, BudgetEngine.clampChange(1000, 100))
        assertEquals(1200, BudgetEngine.clampChange(1000, 5000))
        assertEquals(950, BudgetEngine.clampChange(1000, 950))
    }
    @Test fun allocationAlwaysSumsToAmount() {
        for (amt in listOf(0L, 1L, 99L, 10001L)) for (w in listOf(listOf(1), listOf(1, 1, 1), listOf(5, 3, 2), listOf(0, 0)))
            assertEquals(amt, BudgetEngine.allocate(amt, w).sum())
    }
    @Test fun goalMonthly() {
        assertEquals(34, BudgetEngine.monthlyForGoal(1000, 0, 30))
        assertEquals(0, BudgetEngine.monthlyForGoal(1000, 1000, 3))
    }
    @Test fun moneyParse() {
        assertEquals(1250L, Money.parse("12.5", "USD")); assertEquals(1250L, Money.parse("12,50", "USD"))
        assertNull(Money.parse("12.345", "USD")); assertNull(Money.parse("abc", "USD"))
        assertEquals(500L, Money.parse("500", "JPY"))
    }
}

class MoneyPlainTest {
    @org.junit.Test fun plainRoundTrips() {
        org.junit.Assert.assertEquals("12.50", com.jinatra.pursio.core.Money.plain(1250, "USD"))
        org.junit.Assert.assertEquals("0.05", com.jinatra.pursio.core.Money.plain(5, "USD"))
        org.junit.Assert.assertEquals("1500", com.jinatra.pursio.core.Money.plain(1500, "JPY"))
        org.junit.Assert.assertEquals(1250L, com.jinatra.pursio.core.Money.parse(com.jinatra.pursio.core.Money.plain(1250, "USD"), "USD"))
    }
}

class OrdinalTest {
    @org.junit.Test fun ordinals() {
        val o = com.jinatra.pursio.core.Dates::ordinal
        org.junit.Assert.assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "23rd", "30th", "31st"), listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 23, 30, 31).map(o))
    }
}
