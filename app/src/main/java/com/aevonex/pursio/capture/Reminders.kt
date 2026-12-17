package com.aevonex.pursio.capture

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aevonex.pursio.MainActivity
import com.aevonex.pursio.PursioApp
import com.aevonex.pursio.R
import com.aevonex.pursio.core.Money
import java.util.concurrent.TimeUnit

/** Runs about once a day: adds repeating transactions that came due and, if allowed, reminds about bills. */
class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as PursioApp
        if (!app.prefs.onboarded) return Result.success()
        runCatching { app.repo.runRecurring() }
        if (app.prefs.billReminders) runCatching {
            val due = app.repo.billsNeedingReminder(ahead = app.prefs.reminderDays)
            if (due.isNotEmpty()) Reminders.notifyBills(applicationContext, due.map { it.name to it.amountMinor }, app.prefs.currency)
        }
        return Result.success()
    }
}

object Reminders {
    private const val CHANNEL = "bills"
    /** Runs once a day, starting at the time of day the user chose for reminders. */
    fun schedule(ctx: Context, minuteOfDay: Int = (ctx.applicationContext as PursioApp).prefs.reminderMinute, replace: Boolean = false) {
        val now = java.time.LocalDateTime.now()
        var first = now.toLocalDate().atTime(minuteOfDay / 60, minuteOfDay % 60)
        if (!first.isAfter(now)) first = first.plusDays(1)
        val delay = java.time.Duration.between(now, first).toMinutes().coerceAtLeast(1)
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("daily", if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DailyWorker>(1, TimeUnit.DAYS).setInitialDelay(delay, TimeUnit.MINUTES).build())
    }

    /** Looks at the bills straight away, so turning reminders on does not wait up to a day for the first notice. */
    fun checkNow(ctx: Context) {
        WorkManager.getInstance(ctx).enqueue(androidx.work.OneTimeWorkRequestBuilder<DailyWorker>().build())
    }

    fun canNotify(ctx: Context) = android.os.Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun notifyBills(ctx: Context, bills: List<Pair<String, Long>>, currency: String) {
        if (!canNotify(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Bill reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val title = if (bills.size == 1) "${bills[0].first} is due soon" else "${bills.size} bills are due soon"
        val text = bills.joinToString(", ") { "${it.first} ${Money.format(it.second, currency)}" }
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_launcher_monochrome).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build()
        NotificationManagerCompat.from(ctx).notify(1001, n)
    }
}
