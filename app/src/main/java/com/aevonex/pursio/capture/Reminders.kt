package com.aevonex.pursio.capture

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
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
import com.aevonex.pursio.EXTRA_GOAL
import com.aevonex.pursio.MainActivity
import com.aevonex.pursio.PursioApp
import com.aevonex.pursio.R
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.GoalE
import com.aevonex.pursio.engine.GoalStamps
import kotlinx.coroutines.flow.first
import java.time.LocalDate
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

/** The optional daily savings reminder. Silent when nothing is open, or today already has its stamp. */
class GoalNudgeWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as PursioApp
        if (!app.prefs.onboarded || !app.prefs.goalNudge) return Result.success()
        runCatching {
            val saved = app.repo.allTxns.first().filter { GoalStamps.isGoalTxn(it.id) }
            if (LocalDate.now() in GoalStamps.days(saved)) return@runCatching
            val goal = app.repo.goals.first().filter { it.savedMinor < it.targetMinor }
                .maxByOrNull { it.savedMinor.toDouble() / it.targetMinor } ?: return@runCatching
            Reminders.notifyGoal(applicationContext, goal, app.prefs.currency)
        }
        return Result.success()
    }
}

/** "Not today" on the savings reminder. */
class NudgeDismiss : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Reminders.clearNudge(context)
}

object Reminders {
    private const val CHANNEL = "bills"
    private const val SAVING_CHANNEL = "saving"
    private const val NUDGE_ID = 1002

    /** Starts, moves or stops the daily savings reminder to match the settings. */
    fun scheduleNudge(ctx: Context, replace: Boolean = false) {
        val prefs = (ctx.applicationContext as PursioApp).prefs
        val work = WorkManager.getInstance(ctx)
        if (!prefs.goalNudge) { work.cancelUniqueWork("goalNudge"); clearNudge(ctx); return }
        work.enqueueUniquePeriodicWork("goalNudge", if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<GoalNudgeWorker>(1, TimeUnit.DAYS).setInitialDelay(minutesUntil(prefs.goalNudgeMinute), TimeUnit.MINUTES).build())
    }

    private fun minutesUntil(minuteOfDay: Int): Long {
        val now = java.time.LocalDateTime.now()
        var first = now.toLocalDate().atTime(minuteOfDay / 60, minuteOfDay % 60)
        if (!first.isAfter(now)) first = first.plusDays(1)
        return java.time.Duration.between(now, first).toMinutes().coerceAtLeast(1)
    }

    fun clearNudge(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(NUDGE_ID)

    fun notifyGoal(ctx: Context, goal: GoalE, currency: String) {
        if (!canNotify(ctx)) return
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(SAVING_CHANNEL, "Savings reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val percent = GoalStamps.percent(goal.savedMinor, goal.targetMinor)
        val title = if (percent == 0) "Your pouch is waiting \uD83D\uDC5B" else "Your pouch is $percent% full \uD83D\uDC5B"
        val text = "Only ${Money.format(goal.targetMinor - goal.savedMinor, currency)} left for ${goal.name}."
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java).putExtra(EXTRA_GOAL, goal.id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), flags)
        val notToday = PendingIntent.getBroadcast(ctx, 2, Intent(ctx, NudgeDismiss::class.java), flags)
        val n = NotificationCompat.Builder(ctx, SAVING_CHANNEL).setSmallIcon(R.drawable.ic_launcher_monochrome).setContentTitle(title).setContentText(text)
            .setContentIntent(open).addAction(0, "Add money", open).addAction(0, "Not today", notToday).setAutoCancel(true).build()
        NotificationManagerCompat.from(ctx).notify(NUDGE_ID, n)
    }
    /** Runs once a day, starting at the time of day the user chose for reminders. */
    fun schedule(ctx: Context, minuteOfDay: Int = (ctx.applicationContext as PursioApp).prefs.reminderMinute, replace: Boolean = false) {
        val delay = minutesUntil(minuteOfDay)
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
