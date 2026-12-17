package com.aevonex.pursio.capture

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.aevonex.pursio.PursioApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Keeps one line about the last message seen, so the user can tell whether capture is reaching the app. */
private fun record(app: PursioApp, source: String, r: Result<com.aevonex.pursio.data.Repository.Captured>) {
    val what = r.fold({ when (it) {
        com.aevonex.pursio.data.Repository.Captured.ADDED -> "added"
        com.aevonex.pursio.data.Repository.Captured.REVIEW -> "sent to Needs review"
        com.aevonex.pursio.data.Repository.Captured.DUPLICATE -> "skipped, already captured"
        com.aevonex.pursio.data.Repository.Captured.IGNORED -> "ignored, it does not look like a payment"
    } }, { "could not be read" })
    val time = java.time.LocalTime.now().withSecond(0).withNano(0)
    app.prefs.setLastCapture(source, "$time, $what")
}

/** Alerts the app must never read: chat apps, crypto exchanges and crypto wallets. */
object Blocklist {
    private val packages = listOf("telegram", "challegram", "binance", "bitget", "bybit", "okx", "okex", "okinc", "kucoin", "coinbase", "kraken", "bitfinex", "huobi", "htx.", "gateio", "gate.io", "mexc", "bingx",
        "bitstamp", "bitpanda", "bitmart", "phemex", "coinex", "uphold", "nexo", "paxful", "crypto", "bitcoin", "blockchain", "metamask", "trustapp", "trustwallet", "exodus", "phantom", "ledger", "trezor", "coinomi", "atomic", "defi", "web3", "tonkeeper", "wallet.crypto")
    private val words = Regex("\\b(binance|bitget|bybit|okx|kucoin|coinbase|kraken|mexc|bingx|huobi|htx|usdt|btc|bitcoin|ethereum|crypto|cryptocurrency|metamask|trust wallet|telegram)\\b", RegexOption.IGNORE_CASE)
    fun blockedPackage(pkg: String): Boolean { val p = pkg.lowercase(); return packages.any { it in p } }
    fun blockedText(text: String): Boolean = words.containsMatchIn(text)
}

private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Reads payment notifications. Only runs once the user turns it on in Android's own settings and in Pursio. */
class PaymentNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val app = application as PursioApp
        if (!app.prefs.captureNotif || sbn.packageName == packageName || sbn.isOngoing || Blocklist.blockedPackage(sbn.packageName)) return
        val e = sbn.notification.extras
        val text = listOfNotNull(e.getCharSequence(Notification.EXTRA_TITLE), e.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: e.getCharSequence(Notification.EXTRA_TEXT))
            .joinToString(". ") { it.toString() }
        if (text.isBlank()) return
        scope.launch { record(app, "Notification", runCatching { app.repo.capture(text, "notification", sbn.postTime) }) }
    }
}

/** Reads incoming SMS when the user grants the permission and turns this on. Messages are not stored unless they need review. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val app = context.applicationContext as PursioApp
        if (!app.prefs.captureSms) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val body = msgs.joinToString("") { it.messageBody.orEmpty() }
        val pending = goAsync()
        scope.launch { try { record(app, "SMS", runCatching { app.repo.capture(body, "sms") }) } finally { pending.finish() } }
    }
}
