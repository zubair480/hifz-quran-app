package com.hifz.app.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.hifz.app.HifzApplication
import com.hifz.app.audio.ReciterDownloadWorker
import com.hifz.app.data.Reciters
import com.hifz.app.data.TajweedSensitivity
import com.hifz.app.notifications.Reminders
import com.hifz.app.ui.OptionPill
import com.hifz.app.ui.ReciterChips
import com.hifz.app.ui.SectionHeader
import com.hifz.app.ui.theme.Gold
import com.hifz.app.ui.theme.MistakeRed
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(app: HifzApplication, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by app.stateRepository.state.collectAsState()
    val prefs = state.prefs
    val repo = app.stateRepository

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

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
                "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Spacer(Modifier.height(8.dp))

        SectionHeader("Default reciter")
        ReciterChips(
            selectedId = prefs.defaultReciterId,
            onSelect = { r -> repo.setPrefs { it.copy(defaultReciterId = r.id) } },
        )
        Spacer(Modifier.height(16.dp))

        SectionHeader("Daily goal")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10, 15, 20, 30).forEach { m ->
                OptionPill("$m min", prefs.dailyGoalMinutes == m, {
                    repo.setPrefs { it.copy(dailyGoalMinutes = m) }
                })
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "New ayat per session",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 3, 5).forEach { n ->
                OptionPill("$n", prefs.newAyatPerSession == n, {
                    repo.setPrefs { it.copy(newAyatPerSession = n) }
                })
            }
        }
        Spacer(Modifier.height(16.dp))

        SectionHeader("Reminders")
        SettingSwitch(
            "Daily reminder",
            "Nudge at ${"%02d:%02d".format(prefs.reminderHour, prefs.reminderMinute)} if today's plan isn't done",
            prefs.remindersEnabled,
        ) { enabled ->
            repo.setPrefs { it.copy(remindersEnabled = enabled) }
            Reminders.scheduleDaily(context, prefs.reminderHour, prefs.reminderMinute, enabled)
            if (enabled && Build.VERSION.SDK_INT >= 33) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(6 to 0, 12 to 0, 18 to 0, 21 to 0).forEach { (h, m) ->
                OptionPill(
                    "%02d:%02d".format(h, m),
                    prefs.reminderHour == h && prefs.reminderMinute == m,
                    {
                        repo.setPrefs { it.copy(reminderHour = h, reminderMinute = m) }
                        Reminders.scheduleDaily(context, h, m, prefs.remindersEnabled)
                    },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        SettingSwitch(
            "Weekly summary",
            "A recap of your week every Friday",
            prefs.weeklySummaryEnabled,
        ) { enabled -> repo.setPrefs { it.copy(weeklySummaryEnabled = enabled) } }
        Spacer(Modifier.height(16.dp))

        SectionHeader("Offline audio")
        val wm = WorkManager.getInstance(context)
        val totalAyat = app.quranData.totalAyahCount
        var downloadReciterId by remember { mutableStateOf(prefs.defaultReciterId) }
        var deleteTick by remember { mutableIntStateOf(0) }
        val downloadWork by wm
            .getWorkInfosForUniqueWorkFlow(ReciterDownloadWorker.WORK_NAME)
            .collectAsState(initial = emptyList())
        val active = downloadWork.firstOrNull {
            it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED
        }
        val activeReciter = active?.progress?.getString(ReciterDownloadWorker.KEY_RECITER)
            ?.let { Reciters.byId(it) }
        val dlDone = active?.progress?.getInt(ReciterDownloadWorker.KEY_DONE, 0) ?: 0
        val dlTotal = (active?.progress?.getInt(ReciterDownloadWorker.KEY_TOTAL, totalAyat) ?: totalAyat)
            .coerceAtLeast(1)
        // Recompute the on-disk summary when a download stops or something is deleted.
        val downloadedMap = remember(active == null, deleteTick) {
            Reciters.all.associate {
                it.id to Pair(app.audioPlayer.downloadedCount(it), app.audioPlayer.downloadedBytes(it))
            }
        }

        val dlReciter = Reciters.byId(downloadReciterId)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "Download a full reciter so the whole Qur'an plays with no internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                ReciterChips(
                    selectedId = downloadReciterId,
                    onSelect = { downloadReciterId = it.id },
                )
                Spacer(Modifier.height(12.dp))
                if (active != null) {
                    Text(
                        "Downloading ${(activeReciter ?: dlReciter).name}…",
                        style = MaterialTheme.typography.labelMedium,
                        color = Gold,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { dlDone.toFloat() / dlTotal },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                        color = Gold,
                        trackColor = MaterialTheme.colorScheme.surface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "$dlDone / $dlTotal ayat · keeps going in the background",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { wm.cancelUniqueWork(ReciterDownloadWorker.WORK_NAME) },
                        shape = RoundedCornerShape(50),
                    ) { Text("Cancel") }
                } else {
                    val estSize = if (dlReciter.bitrate >= 128) "~1.4 GB" else "~0.75 GB"
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            val req = OneTimeWorkRequestBuilder<ReciterDownloadWorker>()
                                .setInputData(workDataOf(ReciterDownloadWorker.KEY_RECITER to downloadReciterId))
                                .setConstraints(
                                    Constraints.Builder()
                                        .setRequiredNetworkType(NetworkType.CONNECTED)
                                        .build(),
                                )
                                .build()
                            wm.enqueueUniqueWork(
                                ReciterDownloadWorker.WORK_NAME,
                                ExistingWorkPolicy.KEEP,
                                req,
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold),
                    ) {
                        Text(
                            "Download ${dlReciter.shortName} ($estSize)",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }

        // Reciters already saved on the device.
        val savedReciters = Reciters.all.filter { (downloadedMap[it.id]?.first ?: 0) > 0 }
        if (savedReciters.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Saved on this device",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            savedReciters.forEach { r ->
                val (cnt, bytes) = downloadedMap[r.id]!!
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            r.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "$cnt / $totalAyat ayat · ${bytes / 1024 / 1024} MB" +
                                if (cnt >= totalAyat) " · complete" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (cnt >= totalAyat) Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = {
                        app.audioPlayer.deleteDownloads(r)
                        deleteTick++
                    }) {
                        Text("Delete", color = MistakeRed)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        SectionHeader("Recitation scoring")
        Text(
            "Tajweed check sensitivity",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TajweedSensitivity.entries.forEach { s ->
                OptionPill(
                    s.name.lowercase().replaceFirstChar { it.uppercase() },
                    prefs.tajweedSensitivity == s,
                    { repo.setPrefs { it.copy(tajweedSensitivity = s) } },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        SettingSwitch(
            "Keep recordings",
            "Off: recordings are deleted right after scoring (recommended)",
            prefs.keepRecordings,
        ) { keep -> repo.setPrefs { it.copy(keepRecordings = keep) } }
        Spacer(Modifier.height(16.dp))

        SectionHeader("Appearance")
        SettingSwitch("Dark mode", "Deep green night theme", prefs.darkMode) { dark ->
            repo.setPrefs { it.copy(darkMode = dark) }
        }
        Spacer(Modifier.height(16.dp))

        SectionHeader("Backup")
        Button(
            onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_SUBJECT, "Hifz progress backup")
                    putExtra(Intent.EXTRA_TEXT, repo.exportJson())
                }
                context.startActivity(Intent.createChooser(send, "Export Hifz backup"))
            },
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Text("Export progress as JSON")
        }
        Spacer(Modifier.height(16.dp))

        SectionHeader("About")
        Text(
            "Word-by-word playback timing is derived from cpfair/quran-align (CC BY 4.0). " +
                "Qur'an text from the Tanzil Uthmani text; per-ayah audio from cdn.islamic.network.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Gold,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            ),
        )
    }
}
