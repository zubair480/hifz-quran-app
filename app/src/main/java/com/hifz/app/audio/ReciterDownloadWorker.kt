package com.hifz.app.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.hifz.app.HifzApplication
import com.hifz.app.data.Reciters

/**
 * Downloads every ayah of one reciter for fully-offline playback. Runs as a
 * long-running foreground worker (survives leaving the app, shows a progress
 * notification) and is resumable — already-saved ayat are skipped, so if it's
 * interrupted it simply picks up where it left off next time.
 */
class ReciterDownloadWorker(
    ctx: Context,
    params: WorkerParameters,
) : CoroutineWorker(ctx, params) {

    private val app get() = applicationContext as HifzApplication

    override suspend fun doWork(): Result {
        val reciterId = inputData.getString(KEY_RECITER) ?: return Result.failure()
        val reciter = Reciters.byId(reciterId)
        val total = app.quranData.totalAyahCount
        ensureChannel()

        var present = 0
        runCatching { setForeground(foregroundInfo(reciter.name, 0, total)) }
        for (g in 1..total) {
            if (isStopped) return Result.retry()
            val ok = app.audioPlayer.isDownloaded(reciter, g) ||
                app.audioPlayer.downloadAyah(reciter, g)
            if (ok) present++
            if (g % 15 == 0 || g == total) {
                setProgress(workDataOf(KEY_RECITER to reciterId, KEY_DONE to present, KEY_TOTAL to total))
                runCatching { setForeground(foregroundInfo(reciter.name, present, total)) }
            }
        }
        // Retry (WorkManager backs off and re-runs) if any failed to download.
        return if (present >= total) Result.success() else Result.retry()
    }

    private fun foregroundInfo(name: String, done: Int, total: Int): ForegroundInfo {
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setContentTitle("Downloading $name")
            .setContentText("$done / $total ayat saved")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setSilent(true)
            .setProgress(total, done, false)
            .build()
        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIF_ID, notif)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val mgr = applicationContext.getSystemService(NotificationManager::class.java)
            if (mgr.getNotificationChannel(CHANNEL) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL, "Audio downloads", NotificationManager.IMPORTANCE_LOW),
                )
            }
        }
    }

    companion object {
        const val KEY_RECITER = "reciterId"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val WORK_NAME = "reciter_download"
        private const val CHANNEL = "downloads"
        private const val NOTIF_ID = 4711
    }
}
