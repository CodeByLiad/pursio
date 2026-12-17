package com.aevonex.pursio

import com.aevonex.pursio.engine.SplitEngine
import com.aevonex.pursio.engine.SplitEngine.Owed
import com.aevonex.pursio.engine.SplitEngine.Paid
import com.aevonex.pursio.engine.SplitEngine.Settled
import org.junit.Assert.*
import org.junit.Test

class SplitEngineTest {
    @Test fun equalSplitSumsExactly() {
        val s = SplitEngine.equal(1000, listOf("a", "b", "c"))
        assertEquals(1000L, s.values.sum()); assertTrue(s.values.all { it == 333L || it == 334L })
    }
    @Test fun weightedSplitSumsExactly() {
        val s = SplitEngine.byWeights(10_001, mapOf("a" to 5000, "b" to 3000, "c" to 2000))
        assertEquals(10_001L, s.values.sum())
    }
    @Test fun exactMustAddUp() {
        assertTrue(SplitEngine.exactIsValid(100, mapOf("a" to 60L, "b" to 40L)))
        assertFalse(SplitEngine.exactIsValid(100, mapOf("a" to 60L, "b" to 30L)))
        assertFalse(SplitEngine.exactIsValid(100, mapOf("a" to 120L, "b" to -20L)))
    }
    @Test fun balancesAndSettle() {
        // Me paid 90 for three people equally; Sam paid 30 for me and Alex equally.
        val members = listOf("me", "sam", "alex")
        val paid = listOf(Paid("me", 9000), Paid("sam", 3000))
        val owed = listOf(Owed("me", 3000), Owed("sam", 3000), Owed("alex", 3000), Owed("me", 1500), Owed("alex", 1500))
        val b = SplitEngine.balances(members, paid, owed, emptyList())
        assertEquals(4500L, b["me"]); assertEquals(-3000L + 3000L - 0L, b["sam"]!! + 0L); assertEquals(-4500L, b["alex"])
        assertEquals(0L, b.values.sum())
        val after = SplitEngine.balances(members, paid, owed, listOf(Settled("alex", "me", 4500)))
        assertEquals(0L, after["me"]); assertEquals(0L, after["alex"])
    }
    @Test fun simplifyUsesFewPayments() {
        val t = SplitEngine.simplify(mapOf("a" to 5000L, "b" to -3000L, "c" to -2000L))
        assertEquals(2, t.size); assertEquals(5000L, t.sumOf { it.amountMinor })
        assertTrue(t.all { it.to == "a" })
        assertTrue(SplitEngine.simplify(mapOf("a" to 0L, "b" to 0L)).isEmpty())
    }
}
