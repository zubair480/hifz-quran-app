package com.hifz.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.hifz.app.HifzApplication
import com.hifz.app.MainActivity
import com.hifz.app.R
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object Reminders {
    const val CHANNEL_ID = "hifz_reminders"
    private const val DAILY_WORK = "hifz_daily_reminder"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Daily reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Reminders for your daily memorization plan and streak" }
        )
    }

    /** (Re)schedules the daily check near the user's chosen reminder time. */
    fun scheduleDaily(context: Context, hour: Int, minute: Int, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(DAILY_WORK)
            return
        }
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(LocalTime.of(hour, minute))
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next)

        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay.toMinutes(), TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(DAILY_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun notify(context: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val intent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }
}

/**
 * Fires around the user's reminder time. Nudges if today's plan isn't done,
 * with a stronger streak-at-risk message when a streak is about to lapse.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val app = applicationContext as? HifzApplication ?: return Result.success()
        val repo = app.stateRepository
        val state = repo.state.value
        if (!state.prefs.onboarded || !state.prefs.remindersEnabled) return Result.success()

        val todayDone = repo.todayActivity(state).minutes >= state.prefs.dailyGoalMinutes
        if (todayDone) return Result.success()

        val streak = repo.streak(state)
        if (streak > 0) {
            Reminders.notify(
                applicationContext, 2,
                "Your $streak-day streak is at risk",
                "A few minutes of review today keeps it alive.",
            )
        } else {
            Reminders.notify(
                applicationContext, 1,
                "Time for today's hifz",
                "Your memorization plan for today is waiting.",
            )
        }
        return Result.success()
    }
}
