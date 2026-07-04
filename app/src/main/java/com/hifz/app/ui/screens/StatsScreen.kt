package com.hifz.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.hifz.app.HifzApplication
import com.hifz.app.ui.StatCard
import com.hifz.app.ui.theme.Gold
import com.hifz.app.ui.theme.GoldBright
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatsScreen(app: HifzApplication, onBack: () -> Unit) {
    val state by app.stateRepository.state.collectAsState()
    val repo = app.stateRepository
    val quran = app.quranData

    val memorized = repo.memorizedCount(state)
    // Standard mushaf has 604 pages over 6236 ayat
    val pages = (memorized / (quran.totalAyahCount / 604f))
    val streak = repo.streak(state)

    val recentScores = state.attempts.takeLast(60).map { it.overallScore }
    val avgAccuracy = if (recentScores.isEmpty()) 0 else recentScores.average().roundToInt()

    val today = LocalDate.now()
    val todayEpoch = today.toEpochDay()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Gold)
            }
            Text(
                "Progress & Stats",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Pages", if (pages < 1f && pages > 0f) "%.1f".format(pages) else "${pages.toInt()}", "memorized", Modifier.weight(1f))
            StatCard("Streak", "$streak", "days", Modifier.weight(1f))
            StatCard("Accuracy", "$avgAccuracy%", "recent avg", Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))

        // Overall completion
        val completion = memorized.toFloat() / quran.totalAyahCount
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row {
                    Text(
                        "Qur'an completion",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "$memorized / ${quran.totalAyahCount} ayat",
                        style = MaterialTheme.typography.labelMedium,
                        color = Gold,
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { completion },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Gold,
                    trackColor = MaterialTheme.colorScheme.surface,
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        // Calendar heatmap (current month)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "${today.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} activity",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                val daysInMonth = today.lengthOfMonth()
                val firstOfMonth = today.withDayOfMonth(1)
                val maxWork = (1..daysInMonth).maxOf { d ->
                    val act = state.activity[(firstOfMonth.toEpochDay() + d - 1).toString()]
                    (act?.ayatMemorized ?: 0) + (act?.ayatRevised ?: 0)
                }.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0 until 5).forEach { week ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..7).forEach { dow ->
                                val day = week * 7 + dow
                                if (day <= daysInMonth) {
                                    val act = state.activity[(firstOfMonth.toEpochDay() + day - 1).toString()]
                                    val work = (act?.ayatMemorized ?: 0) + (act?.ayatRevised ?: 0)
                                    val intensity = work.toFloat() / maxWork
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (work > 0) Gold.copy(alpha = 0.25f + 0.75f * intensity)
                                                else MaterialTheme.colorScheme.surface
                                            ),
                                    ) {
                                        Text(
                                            "$day",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (intensity > 0.5f) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f).height(34.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // 7-day minutes bar chart
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Minutes · last 7 days",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                val week = (6 downTo 0).map { offset ->
                    val epoch = todayEpoch - offset
                    val date = LocalDate.ofEpochDay(epoch)
                    val minutes = state.activity[epoch.toString()]?.minutes ?: 0
                    date to minutes
                }
                val maxMin = week.maxOf { it.second }.coerceAtLeast(1)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                ) {
                    week.forEach { (date, minutes) ->
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (minutes > 0) {
                                Text(
                                    "$minutes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Gold,
                                )
                            }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height((90f * minutes / maxMin).coerceAtLeast(4f).dp)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(
                                        if (minutes > 0) Gold else MaterialTheme.colorScheme.surface
                                    ),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // Recitation score trend
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Recitation score trend",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                if (recentScores.size < 2) {
                    Text(
                        "Recite with the mic a few times and your trend will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val lineColor = GoldBright
                    Canvas(
                        Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                    ) {
                        val pts = recentScores.mapIndexed { i, s ->
                            Offset(
                                x = size.width * i / (recentScores.size - 1).coerceAtLeast(1),
                                y = size.height * (1f - s / 100f),
                            )
                        }
                        val path = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            pts.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(
                            path,
                            color = lineColor,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        )
                        pts.lastOrNull()?.let {
                            drawCircle(lineColor, radius = 5.dp.toPx(), center = it)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
