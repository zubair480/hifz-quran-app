package com.hifz.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hifz.app.HifzApplication
import com.hifz.app.audio.timing.wordIndexAt
import com.hifz.app.data.AyahRef
import com.hifz.app.data.QuranData
import com.hifz.app.data.Reciters
import com.hifz.app.ui.AyahWordsRow
import com.hifz.app.ui.OptionPill
import com.hifz.app.ui.ReciterChips
import com.hifz.app.ui.theme.Gold
import com.hifz.app.ui.theme.NaskhFamily

/**
 * Lightweight read/listen mode (quran.com-style): a continuous, scrollable
 * surah with a reciter picker, tap-a-verse-to-play with the word-by-word
 * highlight, play-the-whole-surah with auto-scroll, and surah/juz jumping.
 * Deliberately tracks no memorization progress.
 */
@Composable
fun ReadingScreen(app: HifzApplication) {
    val quran = app.quranData
    val state by app.stateRepository.state.collectAsState()

    var surahNumber by rememberSaveable { mutableIntStateOf(state.cursorSurah.coerceIn(1, 114)) }
    var reciterId by remember { mutableStateOf(state.prefs.defaultReciterId) }
    val reciter = Reciters.byId(reciterId)
    val surah = quran.surah(surahNumber)

    val isPlaying by app.audioPlayer.isPlaying.collectAsState()
    val isPreparing by app.audioPlayer.isPreparing.collectAsState()
    val progress by app.audioPlayer.progress.collectAsState()
    var showPicker by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val ayat = remember(surahNumber) { (1..surah.ayahCount).map { AyahRef(surahNumber, it) } }

    // Leaving this surah (or the screen) stops playback.
    DisposableEffect(surahNumber) { onDispose { app.audioPlayer.stop() } }

    // Start each surah from the top (Bismillah / ayah 1).
    LaunchedEffect(surahNumber) { listState.scrollToItem(0) }

    // Honor a jump requested from elsewhere (e.g. Home's "Ayah of the day").
    LaunchedEffect(Unit) {
        app.pendingReadSurah.collect { target ->
            if (target != null) {
                surahNumber = target.coerceIn(1, 114)
                app.pendingReadSurah.value = null
            }
        }
    }

    // Follow the audio: keep the sounding ayah in view.
    LaunchedEffect(progress?.ayahKey) {
        val key = progress?.ayahKey ?: return@LaunchedEffect
        val idx = ayat.indexOfFirst { it.key == key }
        if (idx >= 0) listState.animateScrollToItem(idx)
    }

    fun goSurah(n: Int) {
        app.audioPlayer.stop()
        surahNumber = n.coerceIn(1, 114)
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { goSurah(surahNumber - 1) }, enabled = surahNumber > 1) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Previous surah", tint = Gold)
            }
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showPicker = true }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "${surah.number}. ${surah.englishName}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    "${surah.arabicName} · ${surah.ayahCount} ayat · tap to browse",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { goSurah(surahNumber + 1) }, enabled = surahNumber < 114) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, "Next surah", tint = Gold)
            }
        }
        Spacer(Modifier.height(8.dp))
        ReciterChips(
            selectedId = reciterId,
            onSelect = { reciterId = it.id; app.audioPlayer.changeReciter(it) },
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                if (isPlaying) app.audioPlayer.stop()
                else app.audioPlayer.playSequence(
                    reciter,
                    ayat.map { quran.globalNumber(it) to it.key },
                    repeats = 1,
                )
            },
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = Gold),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (isPreparing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Icon(
                    if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    isPreparing -> "Loading…"
                    isPlaying -> "Stop"
                    else -> "Play from start · ${reciter.shortName}"
                },
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Tap any ayah to play from there",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        // Bismillah header (Al-Fatiha carries it as ayah 1; At-Tawbah has none).
        if (surahNumber != 1 && surahNumber != 9) {
            Text(
                "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                fontFamily = NaskhFamily,
                fontSize = 22.sp,
                color = Gold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }

        LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
            itemsIndexed(ayat) { index, ref ->
                val words = quran.ayahWords(ref)
                val isThisPlaying = progress?.ayahKey == ref.key
                val durationMs = if (isThisPlaying) progress!!.durationMs else 0
                val timings = remember(ref.key, reciterId, durationMs) {
                    if (durationMs > 0) app.wordTiming.timingFor(reciterId, ref, words, durationMs)
                    else emptyList()
                }
                val playingWordIndex = if (isThisPlaying && timings.isNotEmpty())
                    timings.wordIndexAt(progress!!.positionMs).takeIf { it in words.indices } else null

                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isThisPlaying) Gold.copy(alpha = 0.08f) else Color.Transparent)
                        .clickable {
                            // Play from this ayah to the end of the surah.
                            app.audioPlayer.playSequence(
                                reciter,
                                ayat.drop(index).map { quran.globalNumber(it) to it.key },
                                repeats = 1,
                            )
                        }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                ) {
                    AyahWordsRow(
                        words = words,
                        ayahNumber = ref.ayah,
                        emphasized = true,
                        playingWordIndex = playingWordIndex,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showPicker) {
        SurahPicker(
            quran = quran,
            current = surahNumber,
            onPick = { goSurah(it); showPicker = false },
            onDismiss = { showPicker = false },
        )
    }
}

/** Jump-to picker: juz quick chips + the full 114-surah list. */
@Composable
private fun SurahPicker(
    quran: QuranData,
    current: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Jump to") },
        text = {
            Column {
                Text(
                    "By juz",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((1..30).toList()) { j ->
                        OptionPill("$j", selected = false, onClick = {
                            onPick(quran.ayatInJuz(j).first().surah)
                        })
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "By surah",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items((1..114).toList()) { n ->
                        val s = quran.surah(n)
                        val active = n == current
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onPick(n) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "$n",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(34.dp),
                            )
                            Text(
                                s.englishName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (active) Gold else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                s.arabicName,
                                fontFamily = NaskhFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
    )
}
