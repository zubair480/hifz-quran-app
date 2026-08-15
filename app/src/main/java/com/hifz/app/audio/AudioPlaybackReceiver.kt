package com.hifz.app.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hifz.app.HifzApplication

class AudioPlaybackReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PAUSE = "com.hifz.app.PAUSE"
        const val ACTION_RESUME = "com.hifz.app.RESUME"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as HifzApplication
        when (intent.action) {
            ACTION_PAUSE -> app.audioPlayer.pause()
            ACTION_RESUME -> app.audioPlayer.resume()
        }
    }
}
