package com.hifz.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hifz.app.HifzApplication
import com.hifz.app.data.AyahRef
import com.hifz.app.data.MemStatus
import com.hifz.app.ui.OptionPill
import com.hifz.app.ui.theme.Gold
import com.hifz.app.ui.theme.NaskhFamily

private enum class MapMode { BY_JUZ, BY_SURAH }

@Composable
fun MapScreen(app: HifzApplication, onMemorize: () -> Unit, onRevise: () -> Unit) {
    val state by app.stateRepository.state.collectAsState()
    val quran = app.quranData

    var selectedJuz by remember { mutableIntStateOf(quran.juzOf(AyahRef(state.cursorSurah, state.cursorAyah))) }
    var mode by remember { mutableStateOf(MapMode.BY_JUZ) }

    fun juzProgress(juz: Int): Float {
        val ayat = quran.ayatInJuz(juz)
        if (ayat.isEmpty()) return 0f
        val done = ayat.count { state.memorization[it.key]?.status == MemStatus.MEMORIZED }
        return done.toFloat() / ayat.size
    }

    fun surahProgressInJuz(surahNo: Int): Float {
        val surah = quran.surah(surahNo)
        val done = (1..surah.ayahCount).count {
            state.memorization[AyahRef(surahNo, it).key]?.status == MemStatus.MEMORIZED
        }
        return done.toFloat() / surah.ayahCount
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Qur'an Map",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            val total = quran.totalAyahCount
            val done = app.stateRepository.memorizedCount(state)
            Text(
                "${(done * 100f / total).let { if (it > 0f && it < 1f) "<1" else it.toInt().toString() }}% memorized",
                style = MaterialTheme.typography.labelLarge,
                color = Gold,
            )
        }
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionPill("By Juz", mode == MapMode.BY_JUZ, { mode = MapMode.BY_JUZ })
            OptionPill("By Surah", mode == MapMode.BY_SURAH, { mode = MapMode.BY_SURAH })
        }
        Spacer(Modifier.height(16.dp))

        if (mode == MapMode.BY_JUZ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(280.dp),
                userScrollEnabled = false,
            ) {
                items((1..30).toList()) { juz ->
                    JuzCircle(
                        juz = juz,
                        progress = juzProgress(juz),
                        selected = juz == selectedJuz,
                        onClick = { selectedJuz = juz },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LegendDot(Gold, filled = true, label = "Memorized")
                LegendDot(Gold, dashed = true, label = "In progress")
                LegendDot(MaterialTheme.colorScheme.onSurfaceVariant, label = "Not started")
            }
            Spacer(Modifier.height(16.dp))
        }

        // Selected juz detail + surahs inside it (By Juz mode only)
        if (mode == MapMode.BY_JUZ) {
        val juzAyat = quran.ayatInJuz(selectedJuz)
        val progress = juzProgress(selectedJuz)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Juz $selectedJuz",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        when {
                            progress >= 1f -> "Memorized"
                            progress > 0f -> "In progress · ${(progress * 100).toInt()}%"
                            else -> "Not started"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Gold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                val animatedJuzProgress by animateFloatAsState(
                    targetValue = progress,
                    animationSpec = tween(600),
                    label = "juzProgress",
                )
                LinearProgressIndicator(
                    progress = { animatedJuzProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Gold,
                    trackColor = MaterialTheme.colorScheme.surface,
                )
                Spacer(Modifier.height(14.dp))

                quran.surahsInJuz(selectedJuz).forEach { surahNo ->
                    val surah = quran.surah(surahNo)
                    val sp = surahProgressInJuz(surahNo)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${surah.number}. ${surah.englishName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "${(sp * surah.ayahCount).toInt()}/${surah.ayahCount} ayat",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            surah.arabicName,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = NaskhFamily),
                            color = Gold,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "${(sp * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (sp >= 1f) Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            // Jump memorization cursor to the first unmemorized ayah in this juz
                            val target = juzAyat.firstOrNull {
                                state.memorization[it.key]?.status != MemStatus.MEMORIZED
                            } ?: juzAyat.first()
                            app.stateRepository.update {
                                it.copy(cursorSurah = target.surah, cursorAyah = target.ayah)
                            }
                            onMemorize()
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Memorize", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                    }
                    OutlinedButton(
                        onClick = onRevise,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Revise")
                    }
                }
            }
        }
        }

        if (mode == MapMode.BY_SURAH) {
            Text(
                "All 114 surahs",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            quran.surahs.forEach { surah ->
                val sp = surahProgressInJuz(surah.number)
                val memorizedAyat = (sp * surah.ayahCount).toInt()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            selectedJuz = quran.juzOf(AyahRef(surah.number, 1))
                            mode = MapMode.BY_JUZ
                        }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${surah.number}. ${surah.englishName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "$memorizedAyat/${surah.ayahCount} ayat",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        surah.arabicName,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = NaskhFamily),
                        color = Gold,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${(sp * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (sp > 0f) Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun JuzCircle(juz: Int, progress: Float, selected: Boolean, onClick: () -> Unit) {
    val memorized = progress >= 1f
    val inProgress = progress > 0f && progress < 1f
    val outline = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(if (memorized) Gold else Color.Transparent)
            .clickable { onClick() },
    ) {
        Canvas(Modifier.size(46.dp)) {
            val stroke = Stroke(
                width = if (selected) 3.dp.toPx() else 2.dp.toPx(),
                pathEffect = if (inProgress) PathEffect.dashPathEffect(
                    floatArrayOf(8f, 8f)
                ) else null,
            )
            if (!memorized) {
                drawCircle(
                    color = if (inProgress || selected) Gold else outline,
                    radius = size.minDimension / 2f - stroke.width,
                    center = Offset(size.width / 2f, size.height / 2f),
                    style = stroke,
                )
            } else if (selected) {
                drawCircle(
                    color = Color.White,
                    radius = size.minDimension / 2f - stroke.width / 2f,
                    center = Offset(size.width / 2f, size.height / 2f),
                    style = stroke,
                )
            }
        }
        Text(
            "$juz",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (memorized) Color(0xFF0F2B21)
            else if (progress > 0f || selected) Gold
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String, filled: Boolean = false, dashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(12.dp)) {
            if (filled) {
                drawCircle(color)
            } else {
                drawCircle(
                    color,
                    style = Stroke(
                        width = 2f,
                        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(4f, 4f)) else null,
                    ),
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
