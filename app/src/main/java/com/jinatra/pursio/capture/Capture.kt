package com.jinatra.pursio.capture

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jinatra.pursio.PursioApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Reads payment notifications. Only runs once the user turns it on in Android's own settings and in Pursio. */
class PaymentNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val app = application as PursioApp
        if (!app.prefs.captureNotif || sbn.packageName == packageName || sbn.isOngoing) return
        val e = sbn.notification.extras
        val text = listOfNotNull(e.getCharSequence(Notification.EXTRA_TITLE), e.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: e.getCharSequence(Notification.EXTRA_TEXT))
            .joinToString(". ") { it.toString() }
        if (text.isBlank()) return
        scope.launch { runCatching { app.repo.capture(text, "notification", sbn.postTime) } }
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
        scope.launch { try { runCatching { app.repo.capture(body, "sms") } } finally { pending.finish() } }
    }
}
