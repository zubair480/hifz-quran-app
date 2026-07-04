package com.hifz.app.ui.screens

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hifz.app.HifzApplication
import com.hifz.app.data.Reciters
import com.hifz.app.notifications.Reminders
import com.hifz.app.ui.OptionPill
import com.hifz.app.ui.ReciterAvatar
import com.hifz.app.ui.SectionHeader
import com.hifz.app.ui.theme.Gold
import com.hifz.app.ui.theme.NaskhFamily

private enum class StartChoice { FATIHAH, JUZ_AMMA, PICK_JUZ }

@Composable
fun OnboardingScreen(app: HifzApplication, onDone: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var goalMinutes by remember { mutableIntStateOf(15) }
    var startChoice by remember { mutableStateOf(StartChoice.FATIHAH) }
    var pickedJuz by remember { mutableIntStateOf(1) }
    var reciterId by remember { mutableStateOf("alafasy") }

    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(
            "حِفْظ",
            style = MaterialTheme.typography.displayMedium.copy(fontFamily = NaskhFamily),
            color = Gold,
        )
        Text(
            "Hifz",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Your Qur'an memorization companion",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))

        // Step dots
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { i ->
                Box(
                    Modifier
                        .size(if (i == step) 22.dp else 8.dp, 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (i <= step) Gold
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
            }
        }
        Spacer(Modifier.height(20.dp))

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            when (step) {
                0 -> {
                    SectionHeader("Set your daily goal")
                    Text(
                        "How many minutes a day do you want to spend memorizing and revising?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 15, 20, 30).forEach { m ->
                            OptionPill("$m min", goalMinutes == m, { goalMinutes = m })
                        }
                    }
                }

                1 -> {
                    SectionHeader("Pick a starting point")
                    Text(
                        "Where should new memorization begin?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StartOption(
                            "Start from Al-Fatihah",
                            "The very beginning of the Qur'an",
                            startChoice == StartChoice.FATIHAH,
                        ) { startChoice = StartChoice.FATIHAH }
                        StartOption(
                            "Start from Juz 'Amma",
                            "Juz 30 — the shorter surahs",
                            startChoice == StartChoice.JUZ_AMMA,
                        ) { startChoice = StartChoice.JUZ_AMMA }
                        StartOption(
                            "Continue from a juz I know",
                            "Pick the juz you'll memorize next",
                            startChoice == StartChoice.PICK_JUZ,
                        ) { startChoice = StartChoice.PICK_JUZ }
                    }
                    if (startChoice == StartChoice.PICK_JUZ) {
                        Spacer(Modifier.height(12.dp))
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(6),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.height(260.dp),
                        ) {
                            items((1..30).toList()) { juz ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (pickedJuz == juz) Gold
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .clickable { pickedJuz = juz },
                                ) {
                                    Text(
                                        "$juz",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (pickedJuz == juz)
                                            MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    SectionHeader("Choose your reciter")
                    Text(
                        "Their recitation is your listening reference and the model your scoring is measured against. You can change this anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Reciters.all.forEach { reciter ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (reciterId == reciter.id)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable { reciterId = reciter.id }
                                    .padding(12.dp),
                            ) {
                                ReciterAvatar(reciter, size = 40, selected = reciterId == reciter.id)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    reciter.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) {
                TextButton(onClick = { step-- }) { Text("Back") }
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    if (step < 2) {
                        step++
                    } else {
                        val (s, a) = when (startChoice) {
                            StartChoice.FATIHAH -> 1 to 1
                            StartChoice.JUZ_AMMA -> 78 to 1
                            StartChoice.PICK_JUZ -> {
                                val start = app.quranData.ayatInJuz(pickedJuz).first()
                                start.surah to start.ayah
                            }
                        }
                        val prefs = app.stateRepository.state.value.prefs.copy(
                            dailyGoalMinutes = goalMinutes,
                            defaultReciterId = reciterId,
                        )
                        app.stateRepository.completeOnboarding(prefs, s, a)
                        Reminders.scheduleDaily(app, prefs.reminderHour, prefs.reminderMinute, true)
                        onDone()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Gold,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    if (step < 2) "Next" else "Begin",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun StartOption(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable { onClick() }
            .padding(14.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
