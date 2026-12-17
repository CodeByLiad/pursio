package com.aevonex.pursio.capture

import org.junit.Assert.*
import org.junit.Test

class BlocklistTest {
    @Test fun chatAndCryptoAppsAreBlocked() {
        listOf("org.telegram.messenger", "org.thunderdog.challegram", "com.binance.dev", "com.bitget.exchange", "com.bybit.app", "com.okinc.okex.gp", "io.metamask", "com.wallet.crypto.trustapp", "piuk.blockchain.android")
            .forEach { assertTrue(it, Blocklist.blockedPackage(it)) }
    }
    @Test fun bankingAndMessagingAppsAreNot() {
        listOf("com.google.android.gm", "com.truecaller", "com.google.android.apps.messaging", "com.bkash.customerapp", "com.android.vending").forEach { assertFalse(it, Blocklist.blockedPackage(it)) }
    }
    @Test fun cryptoWordsInTextAreBlocked() {
        assertTrue(Blocklist.blockedText("You bought 50 USDT on Binance"))
        assertTrue(Blocklist.blockedText("Withdrawal of 0.01 BTC"))
        assertFalse(Blocklist.blockedText("Payment of 500 BDT at Fresh Bakery"))
    }
}
