package com.hifz.app.data

import kotlinx.serialization.Serializable

@Serializable
enum class RepeatTargetMode { COUNT, SCORE }

@Serializable
enum class TajweedSensitivity { LOW, MEDIUM, HIGH }

@Serializable
data class UserPrefs(
    val onboarded: Boolean = false,
    val dailyGoalMinutes: Int = 15,
    val newAyatPerSession: Int = 3,
    val defaultReciterId: String = "alafasy",
    val reminderHour: Int = 18,
    val reminderMinute: Int = 0,
    val remindersEnabled: Boolean = true,
    val weeklySummaryEnabled: Boolean = false,
    val repeatTargetMode: RepeatTargetMode = RepeatTargetMode.COUNT,
    val repeatTargetCount: Int = 5,
    val repeatTargetScore: Int = 90,
    /** Silence inserted between Listen repeats, in seconds (0 = back-to-back). */
    val pauseSeconds: Int = 0,
    val tajweedSensitivity: TajweedSensitivity = TajweedSensitivity.MEDIUM,
    val darkMode: Boolean = true,
    val keepRecordings: Boolean = false,
)

@Serializable
enum class MemStatus { NOT_STARTED, IN_PROGRESS, MEMORIZED }

@Serializable
data class MemState(
    val status: MemStatus = MemStatus.NOT_STARTED,
    val lastScore: Int = 0,
    val attempts: Int = 0,
)

@Serializable
data class AttemptRecord(
    val ayahKey: String,
    val timestampMs: Long,
    val reciterId: String,
    val overallScore: Int,
    val wordScores: List<Int>,
    val attemptNumber: Int,
)

/** SM-2 style spaced-repetition entry for one ayah. */
@Serializable
data class SrsEntry(
    val dueEpochDay: Long,
    val intervalDays: Int = 1,
    val ease: Double = 2.5,
    val lapses: Int = 0,
)

@Serializable
data class DayActivity(
    val minutes: Int = 0,
    val ayatMemorized: Int = 0,
    val ayatRevised: Int = 0,
    val scoreSum: Int = 0,
    val scoreCount: Int = 0,
)

@Serializable
data class AppState(
    val prefs: UserPrefs = UserPrefs(),
    /** ayahKey -> memorization state */
    val memorization: Map<String, MemState> = emptyMap(),
    /** ayahKey -> spaced repetition schedule */
    val srs: Map<String, SrsEntry> = emptyMap(),
    /** epochDay (as string for JSON map keys) -> activity */
    val activity: Map<String, DayActivity> = emptyMap(),
    /** rolling attempt log, newest last (capped) */
    val attempts: List<AttemptRecord> = emptyList(),
    /** next ayah to memorize, mushaf order */
    val cursorSurah: Int = 1,
    val cursorAyah: Int = 1,
)
