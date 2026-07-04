package com.hifz.app

import android.app.Application
import com.hifz.app.audio.AyahAudioPlayer
import com.hifz.app.audio.RecitationRecorder
import com.hifz.app.audio.timing.DefaultWordTimingProvider
import com.hifz.app.audio.timing.WordTimingProvider
import com.hifz.app.data.QuranData
import com.hifz.app.data.StateRepository
import com.hifz.app.notifications.Reminders
import com.hifz.app.scoring.MockScoringEngine
import com.hifz.app.scoring.ScoringEngine

class HifzApplication : Application() {

    val stateRepository: StateRepository by lazy { StateRepository(this) }
    val quranData: QuranData by lazy { QuranData.get(this) }
    val audioPlayer: AyahAudioPlayer by lazy { AyahAudioPlayer(this) }
    val recorder: RecitationRecorder by lazy { RecitationRecorder(this) }
    val scoringEngine: ScoringEngine by lazy { MockScoringEngine() }
    val wordTiming: WordTimingProvider by lazy { DefaultWordTimingProvider(this) }

    /** When set, Reading Mode jumps to this surah on its next composition (e.g. from Home). */
    val pendingReadSurah = kotlinx.coroutines.flow.MutableStateFlow<Int?>(null)

    override fun onCreate() {
        super.onCreate()
        Reminders.ensureChannel(this)
        val prefs = stateRepository.state.value.prefs
        if (prefs.onboarded) {
            Reminders.scheduleDaily(this, prefs.reminderHour, prefs.reminderMinute, prefs.remindersEnabled)
        }
    }
}
