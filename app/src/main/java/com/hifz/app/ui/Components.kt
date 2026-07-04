package com.hifz.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.State
import kotlin.math.roundToInt
import com.hifz.app.data.Reciter
import com.hifz.app.data.Reciters
import com.hifz.app.ui.theme.Gold
import com.hifz.app.ui.theme.GoldBright
import com.hifz.app.ui.theme.MistakeRed
import com.hifz.app.ui.theme.NaskhFamily
import com.hifz.app.ui.theme.OkGreen

fun scoreColor(score: Int): Color = when {
    score >= 85 -> OkGreen
    score >= 65 -> GoldBright
    else -> MistakeRed
}

@Composable
fun ReciterAvatar(reciter: Reciter, size: Int = 36, selected: Boolean = false) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(reciter.avatarColor)
            .then(
                if (selected) Modifier.border(2.dp, Gold, CircleShape) else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            reciter.initials,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Reciter selector: a horizontal quick-pick chip row plus a button that opens a
 * full picker dialog (there are many reciters now). Selecting one calls [onSelect];
 * the caller is responsible for switching the audio live if something is playing.
 */
@Composable
fun ReciterChips(
    selectedId: String,
    onSelect: (Reciter) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(Reciters.all) { reciter ->
                ReciterChip(reciter, reciter.id == selectedId, onSelect)
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, Gold.copy(alpha = 0.5f), CircleShape)
                .clickable { showPicker = true },
        ) {
            Icon(
                Icons.AutoMirrored.Filled.List,
                contentDescription = "Choose reciter",
                tint = Gold,
                modifier = Modifier.size(22.dp),
            )
        }
    }
    if (showPicker) {
        ReciterPickerDialog(
            selectedId = selectedId,
            onSelect = { onSelect(it); showPicker = false },
            onDismiss = { showPicker = false },
        )
    }
}

@Composable
private fun ReciterChip(reciter: Reciter, selected: Boolean, onSelect: (Reciter) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
            .then(
                if (selected) Modifier.border(1.dp, Gold, RoundedCornerShape(50)) else Modifier
            )
            .clickable { onSelect(reciter) }
            .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
    ) {
        ReciterAvatar(reciter, size = 28, selected = selected)
        Spacer(Modifier.width(6.dp))
        Text(
            reciter.shortName,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Full list of reciters with avatars, tap to choose. */
@Composable
private fun ReciterPickerDialog(
    selectedId: String,
    onSelect: (Reciter) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Choose reciter") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(Reciters.all) { r ->
                    val selected = r.id == selectedId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(r) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                    ) {
                        ReciterAvatar(r, size = 38, selected = selected)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            r.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) Gold else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = Gold)
                        }
                    }
                }
            }
        },
    )
}

/** Live waveform rendered from the recorder's rolling amplitude window. */
@Composable
fun Waveform(
    amplitudes: State<List<Float>>,
    modifier: Modifier = Modifier,
    color: Color = Gold,
) {
    val amps by amplitudes
    Canvas(modifier = modifier.fillMaxWidth().height(48.dp)) {
        val barCount = 48
        val barWidth = size.width / (barCount * 1.6f)
        val gap = size.width / barCount
        val list = List(barCount - amps.size) { 0.04f } + amps.map { it.coerceAtLeast(0.04f) }
        list.forEachIndexed { i, amp ->
            val h = size.height * amp
            drawRoundRect(
                color = color,
                topLeft = Offset(i * gap, (size.height - h) / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

/** Circular progress ring with a big number in the middle. */
@Composable
fun ScoreRing(score: Int, size: Int = 96, label: String? = null) {
    // Animate the sweep filling up and the number counting up when a score lands.
    val animated by animateFloatAsState(
        targetValue = score.toFloat(),
        animationSpec = tween(durationMillis = 750),
        label = "scoreRing",
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size.dp)) {
        val ringColor = scoreColor(score)
        val track = MaterialTheme.colorScheme.surfaceVariant
        Canvas(modifier = Modifier.size(size.dp)) {
            val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke,
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * (animated / 100f),
                useCenter = false,
                style = stroke,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${animated.roundToInt()}",
                style = MaterialTheme.typography.headlineMedium,
                color = ringColor,
                fontWeight = FontWeight.ExtraBold,
            )
            if (label != null) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * One ayah rendered as individual Arabic words (RTL), the shared building block
 * for Memorize, Revise, and Reading Mode. A [playingWordIndex] word gets a soft
 * gold background that tracks the reciter's audio; [mistakeWords] get a red
 * underline — so "being recited now" and "you got this wrong" stay distinct.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AyahWordsRow(
    words: List<String>,
    ayahNumber: Int,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    playingWordIndex: Int? = null,
    mistakeWords: Set<Int> = emptySet(),
    onWordClick: ((Int) -> Unit)? = null,
    fontSize: TextUnit = if (emphasized) 26.sp else 22.sp,
    lineHeight: TextUnit = if (emphasized) 48.sp else 40.sp,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = modifier,
        ) {
            words.forEachIndexed { i, word ->
                val playing = i == playingWordIndex
                val mistaken = i in mistakeWords
                val wordBg by animateColorAsState(
                    targetValue = if (playing) Gold.copy(alpha = 0.38f) else Color.Transparent,
                    animationSpec = tween(220),
                    label = "wordHighlight",
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(wordBg)
                        .then(
                            if (onWordClick != null) Modifier.clickable { onWordClick(i) }
                            else Modifier
                        )
                        .padding(horizontal = 3.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = word,
                        fontFamily = NaskhFamily,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        fontWeight = if (emphasized || playing) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            mistaken -> MistakeRed
                            playing || emphasized -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textDecoration = if (mistaken) TextDecoration.Underline else TextDecoration.None,
                    )
                }
            }
            Text(
                text = "﴿${ayahNumber.toArabicDigits()}﴾",
                fontFamily = NaskhFamily,
                fontSize = if (emphasized) 22.sp else 18.sp,
                color = Gold,
            )
        }
    }
}

private fun Int.toArabicDigits(): String =
    toString().map { c -> ('٠' + (c - '0')) }.joinToString("")

/**
 * Bottom-anchored container for a screen's primary session controls, kept in
 * thumb reach during long Memorize/Revise sittings. Shared shell (rounded top,
 * raised surface); each screen supplies its own controls as the slot content.
 */
@Composable
fun SessionActionBar(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 12.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(vertical = 8.dp),
    )
}

/** Pill-shaped selectable option used for goals, repeat targets, etc. */
@Composable
fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(200),
        label = "pillBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "pillFg",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            color = fg,
        )
    }
}
