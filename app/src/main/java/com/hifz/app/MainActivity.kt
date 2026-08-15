package com.hifz.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.hifz.app.audio.AudioPlaybackService
import com.hifz.app.ui.HifzNavHost
import com.hifz.app.ui.theme.HifzTheme

class MainActivity : ComponentActivity() {

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val app = application as HifzApplication
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (app.audioPlayer.isPlaying.value) {
                        val info = app.audioPlayer.currentPlaybackInfo()
                        if (info != null) {
                            AudioPlaybackService.start(this, info.surahName, info.ayahNumber)
                        } else {
                            AudioPlaybackService.start(this)
                        }
                    }
                }
                Lifecycle.Event.ON_START -> {
                    AudioPlaybackService.stop(this)
                }
                else -> {}
            }
        })
        setContent {
            val state by app.stateRepository.state.collectAsState()
            HifzTheme(darkMode = state.prefs.darkMode) {
                HifzNavHost(app = app, state = state)
            }
        }
    }
}
