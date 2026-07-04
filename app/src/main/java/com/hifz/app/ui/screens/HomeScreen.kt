package com.hifz.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hifz.app.HifzApplication
import com.hifz.app.data.AyahRef
import com.hifz.app.data.MemStatus
import com.hifz.app.ui.StatCard
import com.hifz.app.ui.theme.Gold
import com.hifz.app.ui.theme.GoldBright
import com.hifz.app.ui.theme.NaskhFamily

@Composable
fun HomeScreen(
    app: HifzApplication,
    onMemorize: () -> Unit,
    onRevise: () -> Unit,
    onRead: () -> Unit,
    onStats: () -> Unit,
    onSettings: () -> Unit,
) {
    val state by app.stateRepository.state.collectAsState()
    val repo = app.stateRepository
    val quran = app.quranData

    val streak = repo.streak(state)
    val due = repo.dueRevisions(state)
    val todayActivity = repo.todayActivity(state)
    val cursor = AyahRef(state.cursorSurah, state.cursorAyah)
    val cursorSurah = quran.surah(cursor.surah)
    val goal = state.prefs.dailyGoalMinutes
    val progress = (todayActivity.minutes.toFloat() / goal).coerceIn(0f, 1f)
    val memorized = repo.memorizedCount(state)

    // Deterministic "ayah of the day" (changes daily, same for the whole day).
    val aotd = remember(state) {
        val g = (com.hifz.app.data.StateRepository.today() % quran.totalAyahCount).toInt() + 1
        quran.refFromGlobal(g)
    }
    val aotdSurah = quran.surah(aotd.surah)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "As-salamu alaykum",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Today's plan",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            IconButton(onClick = onStats) {
                Icon(Icons.Filled.BarChart, "Progress & Stats", tint = Gold)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Filled.Settings, "Settings", tint = Gold)
            }
        }
        Spacer(Modifier.height(16.dp))

        // Streak + goal progress card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp)) {
                val flamePulse by rememberInfiniteTransition(label = "flame").animateFloat(
                    initialValue = 1f,
                    targetValue = 1.18f,
                    animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                    label = "flamePulse",
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = GoldBright,
                        modifier = Modifier
                            .size(32.dp)
                            .scale(if (streak > 0) flamePulse else 1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "$streak-day streak",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${todayActivity.minutes} / $goal min",
                        style = MaterialTheme.typography.labelLarge,
                        color = Gold,
                    )
                }
                Spacer(Modifier.height(12.dp))
                val animatedGoal by animateFloatAsState(
                    targetValue = progress,
                    animationSpec = tween(700),
                    label = "goalProgress",
                )
                LinearProgressIndicator(
                    progress = { animatedGoal },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Gold,
                    trackColor = MaterialTheme.colorScheme.surface,
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        // Due today
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PlanCard(
                title = "New memorization",
                value = "${cursorSurah.englishName} ${cursor.ayah}",
                subtitle = "${state.prefs.newAyatPerSession} new ayat queued",
                cta = "Memorize",
                onClick = onMemorize,
                modifier = Modifier.weight(1f),
            )
            PlanCard(
                title = "Revision due",
                value = "${due.size}",
                subtitle = if (due.isEmpty()) "All caught up" else "ayat waiting",
                cta = "Revise",
                onClick = onRevise,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(16.dp))

        // Quick resume: whichever is due first
        val resumeRevise = due.isNotEmpty()
        Button(
            onClick = if (resumeRevise) onRevise else onMemorize,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.onPrimary)
            Spacer(Modifier.width(8.dp))
            Text(
                if (resumeRevise) "Resume — ${due.size} ayat to revise"
                else "Resume — memorize ${cursorSurah.englishName}",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
        Spacer(Modifier.height(12.dp))

        // Read / listen entry point (the Reading tab)
        OutlinedButton(
            onClick = onRead,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Icon(Icons.Filled.AutoStories, null, tint = Gold)
            Spacer(Modifier.width(8.dp))
            Text("Read & listen to the Qur'an", color = Gold, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))

        // Current position preview in Arabic
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Up next · ${cursorSurah.englishName} ${cursor.surah}:${cursor.ayah}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    quran.ayahText(cursor),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = NaskhFamily,
                        lineHeight = MaterialTheme.typography.headlineSmall.fontSize * 1.9,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                title = "Memorized",
                value = "$memorized",
                subtitle = "ayat total",
                modifier = Modifier.weight(1f),
            )
            StatCard(
                title = "Today",
                value = "${todayActivity.ayatMemorized + todayActivity.ayatRevised}",
                subtitle = "ayat worked on",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(16.dp))

        // Ayah of the day — tap to open it in Reading mode.
        Card(
            onClick = {
                app.pendingReadSurah.value = aotd.surah
                onRead()
            },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Ayah of the day · ${aotdSurah.englishName} ${aotd.surah}:${aotd.ayah}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Gold,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    quran.ayahText(aotd),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = NaskhFamily,
                        lineHeight = MaterialTheme.typography.headlineSmall.fontSize * 1.9,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tap to read →",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PlanCard(
    title: String,
    value: String,
    subtitle: String,
    cta: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .align(Alignment.End),
            ) {
                Text(
                    cta,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
