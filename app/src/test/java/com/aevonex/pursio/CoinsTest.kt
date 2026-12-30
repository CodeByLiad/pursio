package com.aevonex.pursio

import com.aevonex.pursio.engine.Coins
import org.junit.Assert.assertEquals
import org.junit.Test

class CoinsTest {
    @Test fun smallAmountUsesFewCoins() {
        assertEquals(listOf(20L to 1L, 10L to 1L), Coins.split(3000, 2).stacks)
    }

    @Test fun hugeAmountStaysOneStack() {
        assertEquals(listOf(1000L to 100L), Coins.split(10_000_000, 2).stacks)
        assertEquals(listOf(1000L to 1000L), Coins.split(100_000_000, 2).stacks)
    }

    @Test fun stacksAddBackToTheAmount() {
        val s = Coins.split(123_456_789, 2)
        assertEquals(123_456_789L, s.stacks.sumOf { it.first * it.second } * 100 + s.restMinor)
    }

    @Test fun currencyWithoutDecimals() {
        assertEquals(Coins.Split(listOf(100L to 1L, 1L to 1L), 0L), Coins.split(101, 0))
    }
}
