package com.hifz.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.content.ContextCompat
import com.hifz.app.HifzApplication
import com.hifz.app.audio.PlaybackProgress
import com.hifz.app.audio.timing.wordIndexAt
import com.hifz.app.data.AttemptRecord
import com.hifz.app.data.AyahRef
import com.hifz.app.data.RepeatTargetMode
import com.hifz.app.data.Reciters
import com.hifz.app.scoring.AttemptScore
import com.hifz.app.ui.AyahWordsRow
import com.hifz.app.ui.OptionPill
import com.hifz.app.ui.ReciterChips
import com.hifz.app.ui.SessionActionBar
import com.hifz.app.ui.ScoreRing
import com.hifz.app.ui.Waveform
import com.hifz.app.ui.scoreColor
import com.hifz.app.ui.theme.Gold
import com.hifz.app.ui.theme.MistakeRed
import com.hifz.app.ui.theme.NaskhFamily

/** Session state for one layered memorize sitting; lives while the screen does. */
private class MemorizeSession(val app: HifzApplication) {
    val quran = app.quranData
    val startAyah = AyahRef(
        app.stateRepository.state.value.cursorSurah,
        app.stateRepository.state.value.cursorAyah,
    )
    /** Ayat layered so far this session; grows one at a time as the user adds. */
    val planned = mutableStateListOf(startAyah)
    val layeredCount: Int get() = planned.size

    /** Which layered ayah is in focus (index into [planned]); newest by default. */
    var focusIndex by mutableStateOf(0)
    val current: AyahRef get() = planned[focusIndex.coerceIn(0, planned.size - 1)]
    val surah: Int get() = current.surah
    val surahAyahCount: Int get() = quran.surah(surah).ayahCount

    /** Selected play/recite range, as absolute ayah numbers within [current]'s surah. */
    var rangeStartAyah by mutableStateOf(startAyah.ayah)
    var rangeEndAyah by mutableStateOf(startAyah.ayah)

    /** ayahKey -> list of overall scores, one per attempt. */
    val history = mutableStateMapOf<String, List<Int>>()
    /** ayahKey -> most recent per-word result, for mistake underlines across a range. */
    val lastScores = mutableStateMapOf<String, AttemptScore>()
    var lastOverall by mutableStateOf<Int?>(null)
    var lastMistakeCount by mutableStateOf(0)
    var lastRangeLabel by mutableStateOf("")
    var showSummary by mutableStateOf(false)
    var finished by mutableStateOf(false)
    val mistakeCounts = mutableStateMapOf<String, Int>()
    val sessionStartMs = System.currentTimeMillis()

    fun attemptsFor(ref: AyahRef): List<Int> = history[ref.key] ?: emptyList()

    // ---- focus navigation over the layered ayat (move back / forward) ----
    fun canGoBack(): Boolean = focusIndex > 0
    fun canGoForward(): Boolean = focusIndex < planned.size - 1
    fun focusPrev() { if (canGoBack()) { focusIndex--; setRangeToFocus() } }
    fun focusForward() { if (canGoForward()) { focusIndex++; setRangeToFocus() } }
    private fun setRangeToFocus() { rangeStartAyah = current.ayah; rangeEndAyah = current.ayah }

    // ---- selected play/recite range (absolute ayah numbers in the current surah) ----
    val rangeLoAyah: Int get() = minOf(rangeStartAyah, rangeEndAyah).coerceIn(1, surahAyahCount)
    val rangeHiAyah: Int get() = maxOf(rangeStartAyah, rangeEndAyah).coerceIn(1, surahAyahCount)
    fun setRange(lo: Int, hi: Int) { rangeStartAyah = lo; rangeEndAyah = hi }
    fun rangeRefs(): List<AyahRef> = (rangeLoAyah..rangeHiAyah).map { AyahRef(surah, it) }
    fun rangeLabel(): String =
        if (rangeLoAyah == rangeHiAyah) "Ayah $rangeLoAyah" else "Ayat $rangeLoAyah–$rangeHiAyah"

    /**
     * Contiguous ayat to show on screen: spans both the layered ayat and the
     * selected range, so a chosen/played sub-range is always visible with the
     * surrounding ayat above and below it.
     *
     * [progress] is also merged in so the currently-sounding ayah stays visible
     * even if the session state was lost and recreated (e.g. navigating away
     * and back while audio continues).
     */
    fun displayRefs(progress: PlaybackProgress? = null): List<AyahRef> {
        val inSurah = planned.filter { it.surah == surah }.map { it.ayah }
        val loLayered = inSurah.minOrNull() ?: current.ayah
        val hiLayered = inSurah.maxOrNull() ?: current.ayah
        var from = minOf(loLayered, rangeLoAyah).coerceIn(1, surahAyahCount)
        var to = maxOf(hiLayered, rangeHiAyah).coerceIn(1, surahAyahCount)
        // Keep the full sequence range visible (survives tab switch)
        val seqRange = app.audioPlayer.playingRange()
        if (seqRange != null) {
            val firstRef = quran.refFromGlobal(seqRange.first)
            val lastRef = quran.refFromGlobal(seqRange.second)
            if (firstRef.surah == surah) {
                from = minOf(from, firstRef.ayah)
                to = maxOf(to, lastRef.ayah)
            }
        }
        return (from..to).map { AyahRef(surah, it) }
    }

    /** The upcoming, not-yet-layered ayah (for "preview next"), or null at the end. */
    fun nextPreviewRef(): AyahRef? = quran.nextAyah(planned.last())

    fun scoreAttempt(reciterId: String) {
        val prefs = app.stateRepository.state.value.prefs
        val overalls = mutableListOf<Int>()
        var mistakes = 0
        rangeRefs().forEach { ref ->
            val words = quran.ayahWords(ref)
            val attemptNumber = attemptsFor(ref).size + 1
            val result = app.scoringEngine.score(
                ayahKey = ref.key,
                words = words,
                attemptNumber = attemptNumber,
                sensitivity = prefs.tajweedSensitivity,
                recording = null,
            )
            history[ref.key] = attemptsFor(ref) + result.overall
            lastScores[ref.key] = result
            result.words.filter { it.isMistake }.forEach {
                mistakeCounts[it.word] = (mistakeCounts[it.word] ?: 0) + 1
            }
            mistakes += result.words.count { it.isMistake }
            app.stateRepository.recordAttempt(
                AttemptRecord(
                    ayahKey = ref.key,
                    timestampMs = System.currentTimeMillis(),
                    reciterId = reciterId,
                    overallScore = result.overall,
                    wordScores = result.words.map { w -> w.score },
                    attemptNumber = attemptNumber,
                )
            )
            overalls += result.overall
        }
        lastOverall = if (overalls.isEmpty()) null else overalls.average().toInt()
        lastMistakeCount = mistakes
        lastRangeLabel = rangeLabel()
    }

    /** True when there's a following ayah to layer (not at the end of the Qur'an). */
    fun hasNext(): Boolean = quran.nextAyah(planned.last()) != null

    fun addNextAyah() {
        val next = quran.nextAyah(planned.last()) ?: return
        planned.add(next)
        focusIndex = planned.size - 1
        setRangeToFocus()
        lastOverall = null
        lastScores.clear()
    }

    fun finishSession() {
        if (finished) return
        finished = true
        val minutes = (((System.currentTimeMillis() - sessionStartMs) / 60000).toInt())
            .coerceIn(1, 90)
        val next = quran.nextAyah(planned.last())
        app.stateRepository.finishMemorizeSession(planned.take(layeredCount), next, minutes)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemorizeScreen(app: HifzApplication) {
    val context = LocalContext.current
    val state by app.stateRepository.state.collectAsState()
    val prefs = state.prefs

    val session = remember(state.cursorSurah, state.cursorAyah) {
        MemorizeSession(app)
    }
    var reciterId by remember { mutableStateOf(prefs.defaultReciterId) }
    val reciter = Reciters.byId(reciterId)

    val isRecording by app.recorder.isRecording.collectAsState()
    val isPlaying by app.audioPlayer.isPlaying.collectAsState()
    val isPreparing by app.audioPlayer.isPreparing.collectAsState()
    val progress by app.audioPlayer.progress.collectAsState()
    val pauseSeconds by app.audioPlayer.pauseSeconds.collectAsState()

    var micDenied by remember { mutableStateOf(false) }
    var showCustomTarget by remember { mutableStateOf(false) }
    var showRangePicker by remember { mutableStateOf(false) }
    var showListenDone by remember { mutableStateOf(false) }
    val ayahListState = rememberLazyListState()
    // Cap the scrollable ayah list to a fraction of screen height so it adapts to
    // short (landscape) and tall devices instead of a single fixed height.
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val ayahListMaxHeight = (screenHeightDp * 0.42f).dp.coerceIn(200.dp, 360.dp)
    val micPulse by rememberInfiniteTransition(label = "mic").animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "micPulse",
    )
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) app.recorder.start() else micDenied = true
    }

    fun toggleRecording() {
        if (isRecording) {
            val file = app.recorder.stop()
            session.scoreAttempt(reciterId)
            if (!prefs.keepRecordings) app.recorder.discard(file)
        } else {
            app.audioPlayer.stop()
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) app.recorder.start()
            else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val surah = session.quran.surah(session.current.surah)
    val attempts = session.attemptsFor(session.current)
    val repeatCount = prefs.repeatTargetCount.coerceAtLeast(1)

    fun listenSelectedRange() {
        if (isPlaying) {
            app.audioPlayer.stop()
        } else {
            val items = session.rangeRefs().map { session.quran.globalNumber(it) to it.key }
            app.audioPlayer.playSequence(
                reciter,
                items,
                repeats = repeatCount,
                gapMs = prefs.pauseSeconds * 1000,
                onComplete = { showListenDone = true },
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
      Column(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Memorize",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    "${surah.englishName} · Ayah ${session.current.ayah} · ${session.layeredCount} in session",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { session.focusPrev() }, enabled = session.canGoBack()) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Previous ayah", tint = Gold)
            }
            IconButton(onClick = { session.focusForward() }, enabled = session.canGoForward()) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, "Next ayah", tint = Gold)
            }
            TextButton(onClick = { session.showSummary = true }) {
                Text("Finish", color = Gold, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))

        ReciterChips(
            selectedId = reciterId,
            onSelect = { reciterId = it.id; app.audioPlayer.changeReciter(it) },
        )
        Spacer(Modifier.height(14.dp))

        // Ayah view: shows the ayat being played/recited (layered + selected range),
        // auto-scrolling to keep the sounding ayah in view with prev/upcoming around it.
        val displayed = session.displayRefs(progress)
        LaunchedEffect(progress?.ayahKey, displayed.size) {
            val key = progress?.ayahKey ?: return@LaunchedEffect
            val idx = displayed.indexOfFirst { it.key == key }
            if (idx >= 0) ayahListState.animateScrollToItem(idx)
        }
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.padding(vertical = 14.dp, horizontal = 14.dp).fillMaxWidth()) {
                LazyColumn(
                    state = ayahListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = ayahListMaxHeight),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(displayed, key = { it.key }) { ref ->
                        val inRange = ref.ayah in session.rangeLoAyah..session.rangeHiAyah
                        Box(Modifier.animateItem()) {
                            AyahFlow(
                                app = app,
                                ref = ref,
                                highlighted = inRange,
                                scored = session.lastScores[ref.key],
                                reciterId = reciterId,
                                progress = progress,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Tap a word to hear it · gold tracks ${reciter.shortName} as it plays",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // Range selection: quick shortcuts over layered ayat + a Custom picker over the whole surah
        run {
            val focusAyah = session.current.ayah
            val firstLayered = session.planned.first().ayah
            val lastLayered = session.planned.last().ayah
            val lo = session.rangeLoAyah
            val hi = session.rangeHiAyah
            val isThis = lo == focusAyah && hi == focusAyah
            val isLast2 = session.layeredCount >= 2 && lo == lastLayered - 1 && hi == lastLayered
            val isAll = session.layeredCount >= 2 && lo == firstLayered && hi == lastLayered
            val isCustom = !isThis && !isLast2 && !isAll
            Text(
                "Play / recite:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OptionPill("This ayah", isThis, onClick = { session.setRange(focusAyah, focusAyah) })
                if (session.layeredCount >= 2) {
                    OptionPill("Last 2", isLast2, onClick = { session.setRange(lastLayered - 1, lastLayered) })
                    OptionPill("All so far", isAll, onClick = { session.setRange(firstLayered, lastLayered) })
                }
                OptionPill(
                    if (isCustom) session.rangeLabel() else "Custom…",
                    isCustom,
                    onClick = { showRangePicker = true },
                )
            }
            Spacer(Modifier.height(12.dp))
        }
        // Preview the upcoming ayah on its own, without adding it
        session.nextPreviewRef()?.let { nextRef ->
            OutlinedButton(
                onClick = {
                    app.audioPlayer.playAyah(
                        reciter, session.quran.globalNumber(nextRef), nextRef.key,
                    )
                },
                shape = RoundedCornerShape(50),
            ) {
                Icon(Icons.Filled.Headphones, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Preview next ayah (${nextRef.ayah})")
            }
            Spacer(Modifier.height(14.dp))
        }

        // Repeat target = how many times Listen loops the selected range
        val presets = listOf(3, 5, 10, 15)
        val isCustomCount = prefs.repeatTargetCount !in presets
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Repeat:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { n ->
                    OptionPill(
                        "$n×",
                        prefs.repeatTargetCount == n,
                        {
                            app.stateRepository.setPrefs {
                                it.copy(repeatTargetMode = RepeatTargetMode.COUNT, repeatTargetCount = n)
                            }
                        },
                    )
                }
                OptionPill(
                    if (isCustomCount) "${prefs.repeatTargetCount}×" else "Custom",
                    isCustomCount,
                    { showCustomTarget = true },
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        // Pause between repeats — silence to recite from memory before the next play.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Pause:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 3, 5, 10).forEach { s ->
                    OptionPill(
                        if (s == 0) "Off" else "${s}s",
                        prefs.pauseSeconds == s,
                        onClick = { app.stateRepository.setPrefs { it.copy(pauseSeconds = s) } },
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // Attempt history strip
        if (attempts.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                attempts.takeLast(5).forEachIndexed { i, score ->
                    val n = attempts.size - attempts.takeLast(5).size + i + 1
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            "${ordinal(n)} $score%",
                            style = MaterialTheme.typography.labelMedium,
                            color = scoreColor(score),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (isRecording) {
            Waveform(amplitudes = app.recorder.amplitudes.collectAsState())
            Spacer(Modifier.height(8.dp))
        }

        AnimatedVisibility(
            visible = session.lastOverall != null,
            enter = fadeIn(tween(300)) + expandVertically(tween(300)),
            exit = fadeOut(tween(200)) + shrinkVertically(tween(200)),
        ) {
          val overall = session.lastOverall ?: 0
          Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                ScoreRing(score = overall, label = session.lastRangeLabel)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        if (session.lastMistakeCount == 0) "Beautiful — no slips detected"
                        else "${session.lastMistakeCount} word${if (session.lastMistakeCount == 1) "" else "s"} to polish",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    session.rangeRefs()
                        .flatMap { session.lastScores[it.key]?.words ?: emptyList() }
                        .filter { it.isMistake }
                        .take(2)
                        .forEach {
                            Text(
                                "· ${it.issue?.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                }
            }
            Spacer(Modifier.height(12.dp))
          }
        }

        if (micDenied) {
            Text(
                "Microphone permission is needed to score your recitation.",
                style = MaterialTheme.typography.bodySmall,
                color = MistakeRed,
            )
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(12.dp))
      } // end scrollable content

      // Bottom, thumb-reach session controls
      SessionActionBar {
        val playInfo = progress
        Text(
            when {
                pauseSeconds > 0 -> "Recite from memory… ${pauseSeconds}s"
                playInfo != null && playInfo.playTotal > 1 ->
                    "Playing ${playInfo.playIndex} of ${playInfo.playTotal} · ${session.rangeLabel()}"
                isPlaying -> "Playing · ${session.rangeLabel()}"
                else -> "Listen loops ${session.rangeLabel()} ${repeatCount}× · recite to score"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { listenSelectedRange() },
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (isPreparing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Gold)
                } else {
                    Icon(
                        if (isPlaying) Icons.Filled.Stop else Icons.Filled.Headphones,
                        null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        isPreparing -> "Loading…"
                        isPlaying -> "Stop"
                        else -> "Listen ${repeatCount}×"
                    },
                    maxLines = 1,
                )
            }

            // Big mic button (pulses while recording)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .scale(if (isRecording) micPulse else 1f)
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(if (isRecording) MistakeRed else Gold)
                    .clickable { toggleRecording() },
            ) {
                Icon(
                    if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = if (isRecording) "Stop and score" else "Recite",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }

            Button(
                onClick = { session.addNextAyah() },
                enabled = session.hasNext(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Gold),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Check, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add next", fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
      }
    } // end screen column

    if (session.showSummary) {
        val allScores = session.history.values.flatten()
        val finalScores = session.planned.mapNotNull { session.history[it.key]?.lastOrNull() }
        val hardestWords = session.mistakeCounts.entries.sortedByDescending { it.value }.take(3)
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {
                TextButton(onClick = { session.finishSession() }) {
                    Text("Alhamdulillah", color = Gold, fontWeight = FontWeight.Bold)
                }
            },
            title = { Text("Session complete") },
            text = {
                Column {
                    Text("Final score: ${if (finalScores.isEmpty()) "—" else "${finalScores.average().toInt()}%"}")
                    Text("Attempts taken: ${allScores.size}")
                    if (hardestWords.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Words that needed the most repeats:")
                        hardestWords.forEach { (word, count) ->
                            Text(
                                "$word  ($count×)",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = NaskhFamily),
                            )
                        }
                    }
                }
            },
        )
    }

    if (showCustomTarget) {
        CustomTargetDialog(
            initial = prefs.repeatTargetCount,
            onDismiss = { showCustomTarget = false },
            onConfirm = { value ->
                app.stateRepository.setPrefs {
                    it.copy(repeatTargetMode = RepeatTargetMode.COUNT, repeatTargetCount = value)
                }
                showCustomTarget = false
            },
        )
    }

    if (showRangePicker) {
        RangePickerDialog(
            ayahCount = session.surahAyahCount,
            initialLo = session.rangeLoAyah,
            initialHi = session.rangeHiAyah,
            onConfirm = { lo, hi ->
                session.setRange(lo, hi)
                showRangePicker = false
            },
            onDismiss = { showRangePicker = false },
        )
    }

    if (showListenDone) {
        AlertDialog(
            onDismissRequest = { showListenDone = false },
            title = { Text("Done listening") },
            text = {
                Text("Keep practicing ${session.rangeLabel()}, or move on to the next ayah?")
            },
            confirmButton = {
                TextButton(
                    onClick = { showListenDone = false; session.addNextAyah() },
                    enabled = session.hasNext(),
                ) {
                    Text("Add next ayah", color = Gold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showListenDone = false; listenSelectedRange() }) {
                    Text("Keep listening")
                }
            },
        )
    }
}

/** Pick any contiguous range of ayat in the current surah by tapping a start then an end. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RangePickerDialog(
    ayahCount: Int,
    initialLo: Int,
    initialHi: Int,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    // lo/hi are ayah numbers (1-based) within the surah.
    var lo by remember { mutableStateOf(initialLo.coerceIn(1, ayahCount)) }
    var hi by remember { mutableStateOf(initialHi.coerceIn(1, ayahCount)) }
    val a = minOf(lo, hi)
    val b = maxOf(lo, hi)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(a, b) }) {
                Text("Set", color = Gold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Choose ayat to play / recite") },
        text = {
            Column {
                Text(
                    "Tap a start ayah, then an end ayah — any range in this surah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    for (num in 1..ayahCount) {
                        OptionPill(
                            "$num",
                            num in a..b,
                            onClick = { if (lo == hi) hi = num else { lo = num; hi = num } },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    if (a == b) "Ayah $a" else "Ayat $a–$b",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    )
}

/** Numeric repeat-count picker (1–50) — how many times Listen loops the range. Persisted as default. */
@Composable
private fun CustomTargetDialog(
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var count by remember { mutableStateOf(initial.coerceIn(1, 50)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(count) }) {
                Text("Set", color = Gold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Custom repeat count") },
        text = {
            Column {
                Text(
                    "How many times Listen loops the selected range.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StepButton("−") { count = (count - 1).coerceAtLeast(1) }
                    Text(
                        "$count×",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(120.dp),
                    )
                    StepButton("+") { count = (count + 1).coerceAtMost(50) }
                }
            }
        },
    )
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Gold.copy(alpha = 0.2f))
            .clickable { onClick() },
    ) {
        Text(label, style = MaterialTheme.typography.headlineSmall, color = Gold, fontWeight = FontWeight.Bold)
    }
}

/**
 * One layered ayah: shared word rendering with a live gold playback highlight
 * (when this ayah is the one currently sounding) and red mistake underlines.
 */
@Composable
private fun AyahFlow(
    app: HifzApplication,
    ref: AyahRef,
    highlighted: Boolean,
    scored: AttemptScore?,
    reciterId: String,
    progress: PlaybackProgress?,
) {
    val words = app.quranData.ayahWords(ref)
    val reciter = Reciters.byId(reciterId)

    val isThisPlaying = progress?.ayahKey == ref.key
    val durationMs = if (isThisPlaying) progress!!.durationMs else 0
    val timings = remember(ref.key, reciterId, durationMs) {
        if (durationMs > 0) app.wordTiming.timingFor(reciterId, ref, words, durationMs)
        else emptyList()
    }
    val playingWordIndex = if (isThisPlaying && timings.isNotEmpty())
        timings.wordIndexAt(progress!!.positionMs).takeIf { it in words.indices } else null

    val mistakeWords = scored?.words
        ?.mapIndexedNotNull { i, w -> i.takeIf { w.isMistake } }
        ?.toSet() ?: emptySet()

    AyahWordsRow(
        words = words,
        ayahNumber = ref.ayah,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlighted) Gold.copy(alpha = 0.12f) else Color.Transparent)
            .padding(if (highlighted) 8.dp else 2.dp),
        emphasized = highlighted,
        playingWordIndex = playingWordIndex,
        mistakeWords = mistakeWords,
        onWordClick = { i ->
            app.audioPlayer.playWord(
                reciter,
                app.quranData.globalNumber(ref),
                wordIndex = i,
                wordCount = words.size,
            )
        },
    )
}

private fun ordinal(n: Int): String = when {
    n % 100 in 11..13 -> "${n}th"
    n % 10 == 1 -> "${n}st"
    n % 10 == 2 -> "${n}nd"
    n % 10 == 3 -> "${n}rd"
    else -> "${n}th"
}
