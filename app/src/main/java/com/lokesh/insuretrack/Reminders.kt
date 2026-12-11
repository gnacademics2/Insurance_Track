package com.lokesh.insuretrack

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Notifier.check(applicationContext)
        return Result.success()
    }
}

object Notifier {
    private const val CHANNEL = "renewals"

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(ctx)
            .enqueueUniquePeriodicWork("daily-check", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    // Reminds 30 and 15 days before expiry, then daily from 7 days before until 15 days after.
    fun check(ctx: Context, test: Boolean = false) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Renewal reminders", NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        fun send(id: Int, title: String, body: String) {
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title).setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(open).setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH).build()
            try { nm.notify(id, n) } catch (_: SecurityException) { }
        }
        if (test) {
            send(1, "InsureTrack reminders are working ✅",
                "You'll be reminded 30 and 15 days before expiry, and every day in the last week.")
            return
        }
        Store.load(ctx).forEach { p ->
            val d = p.daysLeft()
            if (d == 30L || d == 15L || d in -15L..7L) {
                val status = when {
                    d < 0 -> "EXPIRED ${-d} day(s) ago"
                    d == 0L -> "expires TODAY"
                    else -> "expires in $d day(s)"
                }
                send(p.id.hashCode(), "Renew insurance: ${p.regNo.uppercase()}",
                    "${p.owner} · ${p.type} · ${p.insurer} policy $status (${p.expiry.format(FMT)}).")
            }
        }
    }
}
