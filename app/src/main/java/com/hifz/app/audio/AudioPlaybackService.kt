package com.hifz.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.hifz.app.HifzApplication
import com.hifz.app.MainActivity
import com.hifz.app.R

class AudioPlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "audio_playback"
        const val NOTIFICATION_ID = 2
        const val ACTION_STOP = "com.hifz.app.ACTION_STOP_PLAYBACK"
        const val ACTION_PAUSE = "com.hifz.app.ACTION_PAUSE"
        const val ACTION_RESUME = "com.hifz.app.ACTION_RESUME"
        const val EXTRA_SURAH_NAME = "surah_name"
        const val EXTRA_AYAH_NUMBER = "ayah_number"
        const val EXTRA_IS_PLAYING = "is_playing"

        var isRunning = false
            private set

        fun start(context: Context, surahName: String = "", ayahNumber: Int = 0) {
            isRunning = true
            val intent = Intent(context, AudioPlaybackService::class.java).apply {
                putExtra(EXTRA_SURAH_NAME, surahName)
                putExtra(EXTRA_AYAH_NUMBER, ayahNumber)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AudioPlaybackService::class.java))
        }

        fun updatePlayState(context: Context, playing: Boolean) {
            if (!isRunning) return
            context.startService(Intent(context, AudioPlaybackService::class.java).apply {
                putExtra(EXTRA_IS_PLAYING, playing)
            })
        }
    }

    private var currentSurah: String = ""
    private var currentAyah: Int = 0
    private var isNowPlaying: Boolean = true

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                (application as HifzApplication).audioPlayer.stop()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                (application as HifzApplication).audioPlayer.pause()
                return START_STICKY
            }
            ACTION_RESUME -> {
                (application as HifzApplication).audioPlayer.resume()
                return START_STICKY
            }
        }
        intent?.let {
            it.getStringExtra(EXTRA_SURAH_NAME)?.let { s -> currentSurah = s }
            val ayah = it.getIntExtra(EXTRA_AYAH_NUMBER, -1)
            if (ayah > 0) currentAyah = ayah
            if (it.hasExtra(EXTRA_IS_PLAYING)) isNowPlaying = it.getBooleanExtra(EXTRA_IS_PLAYING, true)
        }
        try {
            startForeground(NOTIFICATION_ID, buildNotification())
        } catch (_: Exception) {
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Audio Playback",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, AudioPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val toggleAction = if (isNowPlaying) {
            val pauseIntent = PendingIntent.getService(
                this, 2,
                Intent(this, AudioPlaybackService::class.java).setAction(ACTION_PAUSE),
                PendingIntent.FLAG_IMMUTABLE,
            )
            NotificationCompat.Action(android.R.drawable.ic_media_pause, "Pause", pauseIntent)
        } else {
            val resumeIntent = PendingIntent.getService(
                this, 3,
                Intent(this, AudioPlaybackService::class.java).setAction(ACTION_RESUME),
                PendingIntent.FLAG_IMMUTABLE,
            )
            NotificationCompat.Action(android.R.drawable.ic_media_play, "Play", resumeIntent)
        }

        val text = if (currentAyah > 0) "$currentSurah \u00b7 $currentAyah" else "Playing audio"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(if (isNowPlaying) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause)
            .setContentIntent(openIntent)
            .addAction(toggleAction)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .build()
    }
}
