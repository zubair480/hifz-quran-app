package com.hifz.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.hifz.app.ui.HifzNavHost
import com.hifz.app.ui.theme.HifzTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as HifzApplication
        setContent {
            HifzRoot(app)
        }
    }

    override fun onPause() {
        super.onPause()
        (application as HifzApplication).audioPlayer.stop()
    }
}

@Composable
private fun HifzRoot(app: HifzApplication) {
    val state by app.stateRepository.state.collectAsState()
    HifzTheme(darkMode = state.prefs.darkMode) {
        HifzNavHost(app = app, state = state)
    }
}
