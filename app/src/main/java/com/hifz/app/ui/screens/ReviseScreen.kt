package com.hifz.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.hifz.app.HifzApplication
import com.hifz.app.audio.timing.wordIndexAt
import com.hifz.app.data.AttemptRecord
import com.hifz.app.data.AyahRef
import com.hifz.app.data.RecallGrade
import com.hifz.app.data.Reciters
import com.hifz.app.data.Srs
import com.hifz.app.ui.AyahWordsRow
import com.hifz.app.ui.ScoreRing
import com.hifz.app.ui.SessionActionBar
import com.hifz.app.ui.Waveform
import com.hifz.app.ui.scoreColor
import com.hifz.app.ui.theme.Gold
import com.hifz.app.ui.theme.MistakeRed
import com.hifz.app.ui.theme.NaskhFamily
import com.hifz.app.ui.theme.OkGreen

@Composable
fun ReviseScreen(app: HifzApplication) {
    val context = LocalContext.current
    val state by app.stateRepository.state.collectAsState()
    val prefs = state.prefs
    val quran = app.quranData

    // Snapshot of today's queue, taken once per screen visit.
    val queue = remember { mutableStateListOf<AyahRef>().apply { addAll(app.stateRepository.dueRevisions()) } }
    var index by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var lastScore by remember { mutableStateOf<Int?>(null) }
    val sessionScores = remember { mutableStateListOf<Pair<AyahRef, Int?>>() }
    val weakAyat = remember { mutableStateListOf<AyahRef>() }
    val sessionStartMs = remember { System.currentTimeMillis() }
    var minutesLogged by remember { mutableStateOf(false) }

    val isRecording by app.recorder.isRecording.collectAsState()
    val isPlaying by app.audioPlayer.isPlaying.collectAsState()
    val progress by app.audioPlayer.progress.collectAsState()
    var attemptCounter by remember { mutableIntStateOf(1) }
    val micPulse by rememberInfiniteTransition(label = "mic").animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "micPulse",
    )

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) app.recorder.start() }

    fun logSessionMinutes() {
        if (!minutesLogged) {
            minutesLogged = true
            app.stateRepository.logMinutes(
                (((System.currentTimeMillis() - sessionStartMs) / 60000).toInt()).coerceIn(1, 90)
            )
        }
    }

    fun advance(ref: AyahRef, grade: RecallGrade, score: Int?) {
        app.stateRepository.applyRevision(ref, grade, score)
        sessionScores.add(ref to score)
        if (grade == RecallGrade.AGAIN || grade == RecallGrade.HARD) weakAyat.add(ref)
        revealed = false
        lastScore = null
        attemptCounter++
        index++
        if (index >= queue.size) logSessionMinutes()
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
        Text(
            "Revise",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        when {
            queue.isEmpty() -> {
                Spacer(Modifier.height(48.dp))
                EmptyRevise("Nothing due today", "Memorize new ayat and they'll appear here for review on a spaced schedule.")
            }

            index >= queue.size -> {
                // Session summary
                Spacer(Modifier.height(24.dp))
                val scored = sessionScores.mapNotNull { it.second }
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        Modifier.padding(20.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "Session complete",
                            style = MaterialTheme.typography.titleLarge,
                            color = Gold,
                        )
                        Spacer(Modifier.height(12.dp))
                        if (scored.isNotEmpty()) {
                            ScoreRing(score = scored.average().toInt(), label = "accuracy")
                            Spacer(Modifier.height(12.dp))
                        }
                        Text(
                            "${sessionScores.size} ayat reviewed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (weakAyat.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Needs extra attention:",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            weakAyat.distinct().take(5).forEach { ref ->
                                Text(
                                    "${quran.surah(ref.surah).englishName} ${ref.surah}:${ref.ayah}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MistakeRed,
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                val ref = queue[index]
                val surah = quran.surah(ref.surah)
                val reciter = Reciters.byId(prefs.defaultReciterId)

                Text(
                    "Card ${index + 1} of ${queue.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val animatedReviseProgress by animateFloatAsState(
                    targetValue = (index.toFloat() / queue.size).coerceIn(0f, 1f),
                    animationSpec = tween(500),
                    label = "reviseProgress",
                )
                LinearProgressIndicator(
                    progress = { animatedReviseProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Gold,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(Modifier.height(20.dp))

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        Modifier.padding(18.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "${surah.englishName} · ${ref.surah}:${ref.ayah}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Gold,
                        )
                        Spacer(Modifier.height(14.dp))
                        if (revealed) {
                            val words = quran.ayahWords(ref)
                            val isThisPlaying = progress?.ayahKey == ref.key
                            val durationMs = if (isThisPlaying) progress!!.durationMs else 0
                            val timings = remember(ref.key, prefs.defaultReciterId, durationMs) {
                                if (durationMs > 0)
                                    app.wordTiming.timingFor(prefs.defaultReciterId, ref, words, durationMs)
                                else emptyList()
                            }
                            val playingWordIndex = if (isThisPlaying && timings.isNotEmpty())
                                timings.wordIndexAt(progress!!.positionMs).takeIf { it in words.indices }
                            else null
                            AyahWordsRow(
                                words = words,
                                ayahNumber = ref.ayah,
                                emphasized = true,
                                playingWordIndex = playingWordIndex,
                                modifier = Modifier.fillMaxWidth(),
                                onWordClick = { i ->
                                    app.audioPlayer.playWord(
                                        reciter, quran.globalNumber(ref), i, words.size,
                                    )
                                },
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { revealed = true },
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Filled.Visibility,
                                        null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Recite from memory, then tap to reveal",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))

                if (isRecording) {
                    Waveform(amplitudes = app.recorder.amplitudes.collectAsState())
                    Spacer(Modifier.height(12.dp))
                }

                lastScore?.let { score ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Scored $score%",
                            style = MaterialTheme.typography.titleLarge,
                            color = scoreColor(score),
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Scheduled ${Srs.gradeFromScore(score).name.lowercase().replaceFirstChar { it.uppercase() }} — tap Next to continue",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Spacer(Modifier.height(8.dp))
            }
        }
      } // end scrollable content

      // Bottom, thumb-reach controls (only during an active card)
      if (queue.isNotEmpty() && index < queue.size) {
        val ref = queue[index]
        val reciter = Reciters.byId(prefs.defaultReciterId)
        SessionActionBar {
            if (lastScore != null) {
                Button(
                    onClick = { advance(ref, Srs.gradeFromScore(lastScore!!), lastScore) },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text(
                        "Next card",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isPlaying) app.audioPlayer.stop()
                            else app.audioPlayer.playAyah(
                                reciter, quran.globalNumber(ref), ayahKey = ref.key,
                            )
                        },
                        shape = RoundedCornerShape(50),
                    ) {
                        Icon(Icons.Filled.Headphones, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isPlaying) "Stop" else "Check audio")
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .scale(if (isRecording) micPulse else 1f)
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(if (isRecording) MistakeRed else Gold)
                            .clickable {
                                if (isRecording) {
                                    val file = app.recorder.stop()
                                    val words = quran.ayahWords(ref)
                                    val result = app.scoringEngine.score(
                                        ref.key, words, attemptCounter, prefs.tajweedSensitivity, null,
                                    )
                                    lastScore = result.overall
                                    revealed = true
                                    app.stateRepository.recordAttempt(
                                        AttemptRecord(
                                            ayahKey = ref.key,
                                            timestampMs = System.currentTimeMillis(),
                                            reciterId = prefs.defaultReciterId,
                                            overallScore = result.overall,
                                            wordScores = result.words.map { w -> w.score },
                                            attemptNumber = 1,
                                        )
                                    )
                                    if (!prefs.keepRecordings) app.recorder.discard(file)
                                } else {
                                    app.audioPlayer.stop()
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) app.recorder.start()
                                    else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                    ) {
                        Icon(
                            if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = "Recite and score",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Or rate your recall:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    GradeButton("Again", MistakeRed, Modifier.weight(1f)) {
                        advance(ref, RecallGrade.AGAIN, null)
                    }
                    GradeButton("Hard", Color(0xFFC98B5E), Modifier.weight(1f)) {
                        advance(ref, RecallGrade.HARD, null)
                    }
                    GradeButton("Good", Gold, Modifier.weight(1f)) {
                        advance(ref, RecallGrade.GOOD, null)
                    }
                    GradeButton("Easy", OkGreen, Modifier.weight(1f)) {
                        advance(ref, RecallGrade.EASY, null)
                    }
                }
            }
        }
      }
    }
}

@Composable
private fun GradeButton(label: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.18f))
            .clickable { onClick() }
            .padding(vertical = 12.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun EmptyRevise(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Gold)
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
