package com.hifz.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/**
 * Single source of truth for all persisted app state.
 * State lives in a StateFlow and is written to a JSON file on every mutation.
 */
class StateRepository(context: Context) {

    private val file = File(context.filesDir, "hifz_state.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<AppState> = _state

    private fun loadInitial(): AppState = try {
        if (file.exists()) json.decodeFromString<AppState>(file.readText()) else AppState()
    } catch (e: Exception) {
        AppState()
    }

    fun update(transform: (AppState) -> AppState) {
        val newState = _state.updateAndGet(transform)
        scope.launch {
            writeMutex.withLock {
                try {
                    val tmp = File(file.parentFile, file.name + ".tmp")
                    tmp.writeText(json.encodeToString(AppState.serializer(), newState))
                    if (file.exists()) file.delete()
                    tmp.renameTo(file)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun MutableStateFlow<AppState>.updateAndGet(transform: (AppState) -> AppState): AppState {
        while (true) {
            val prev = value
            val next = transform(prev)
            if (compareAndSet(prev, next)) return next
        }
    }

    // ---------- convenience queries ----------

    companion object {
        fun today(): Long = LocalDate.now().toEpochDay()
    }

    fun exportJson(): String = json.encodeToString(AppState.serializer(), _state.value)

    // ---------- mutations ----------

    fun setPrefs(transform: (UserPrefs) -> UserPrefs) =
        update { it.copy(prefs = transform(it.prefs)) }

    fun completeOnboarding(prefs: UserPrefs, startSurah: Int, startAyah: Int) = update {
        it.copy(
            prefs = prefs.copy(onboarded = true),
            cursorSurah = startSurah,
            cursorAyah = startAyah,
        )
    }

    fun recordAttempt(record: AttemptRecord) = update { s ->
        val mem = s.memorization[record.ayahKey] ?: MemState()
        s.copy(
            attempts = (s.attempts + record).takeLast(500),
            memorization = s.memorization + (record.ayahKey to mem.copy(
                status = if (mem.status == MemStatus.NOT_STARTED) MemStatus.IN_PROGRESS else mem.status,
                lastScore = record.overallScore,
                attempts = mem.attempts + 1,
            )),
        )
    }

    /** Marks ayat memorized, seeds their revision schedule, and advances the cursor. */
    fun finishMemorizeSession(ayahs: List<AyahRef>, nextCursor: AyahRef?, minutes: Int) {
        val today = today()
        update { s ->
            val mem = s.memorization.toMutableMap()
            val srs = s.srs.toMutableMap()
            ayahs.forEach { ref ->
                val prev = mem[ref.key] ?: MemState()
                mem[ref.key] = prev.copy(status = MemStatus.MEMORIZED)
                if (ref.key !in srs) srs[ref.key] = Srs.initial(today)
            }
            val dayKey = today.toString()
            val day = s.activity[dayKey] ?: DayActivity()
            s.copy(
                memorization = mem,
                srs = srs,
                activity = s.activity + (dayKey to day.copy(
                    minutes = day.minutes + minutes,
                    ayatMemorized = day.ayatMemorized + ayahs.size,
                )),
                cursorSurah = nextCursor?.surah ?: s.cursorSurah,
                cursorAyah = nextCursor?.ayah ?: s.cursorAyah,
            )
        }
    }

    /** Applies a revision result: reschedules the ayah and logs activity. */
    fun applyRevision(ref: AyahRef, grade: RecallGrade, score: Int?) {
        val today = today()
        update { s ->
            val entry = s.srs[ref.key] ?: Srs.initial(today - 1)
            val dayKey = today.toString()
            val day = s.activity[dayKey] ?: DayActivity()
            s.copy(
                srs = s.srs + (ref.key to Srs.review(entry, grade, today)),
                activity = s.activity + (dayKey to day.copy(
                    ayatRevised = day.ayatRevised + 1,
                    scoreSum = day.scoreSum + (score ?: 0),
                    scoreCount = day.scoreCount + (if (score != null) 1 else 0),
                )),
            )
        }
    }

    fun logMinutes(minutes: Int) {
        if (minutes <= 0) return
        val dayKey = today().toString()
        update { s ->
            val day = s.activity[dayKey] ?: DayActivity()
            s.copy(activity = s.activity + (dayKey to day.copy(minutes = day.minutes + minutes)))
        }
    }

    // ---------- derived data ----------

    fun dueRevisions(state: AppState = _state.value): List<AyahRef> {
        val today = today()
        return state.srs.entries
            .filter { it.value.dueEpochDay <= today }
            .map { AyahRef.fromKey(it.key) }
            .sortedBy { it.surah * 1000 + it.ayah }
    }

    fun memorizedCount(state: AppState = _state.value): Int =
        state.memorization.values.count { it.status == MemStatus.MEMORIZED }

    /** Consecutive days of activity ending today (or yesterday, if today is untouched so far). */
    fun streak(state: AppState = _state.value): Int {
        val days = state.activity.filterValues {
            it.minutes > 0 || it.ayatMemorized > 0 || it.ayatRevised > 0
        }.keys.map { it.toLong() }.toSortedSet()
        if (days.isEmpty()) return 0
        val today = today()
        var cursor = if (today in days) today else today - 1
        if (cursor !in days) return 0
        var streak = 0
        while (cursor in days) {
            streak++
            cursor--
        }
        return streak
    }

    fun todayActivity(state: AppState = _state.value): DayActivity =
        state.activity[today().toString()] ?: DayActivity()
}
