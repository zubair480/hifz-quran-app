package com.hifz.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.hifz.app.R

// Brand palette
val DeepGreen = Color(0xFF0F2B21)
val DeepGreenAlt = Color(0xFF123024)
val GreenSurface = Color(0xFF1A3C2E)
val GreenSurfaceHigh = Color(0xFF224939)
val Gold = Color(0xFFC9A35E)
val GoldBright = Color(0xFFDDB96E)
val Cream = Color(0xFFFAF3E4)
val CreamDim = Color(0xFFEFE5CE)
val InkOnCream = Color(0xFF23301F)
val MistakeRed = Color(0xFFCF6B5B)
val OkGreen = Color(0xFF7FB98A)

@OptIn(ExperimentalTextApi::class)
private fun manrope(weight: FontWeight) = Font(
    R.font.manrope,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

@OptIn(ExperimentalTextApi::class)
private fun naskh(weight: FontWeight) = Font(
    R.font.noto_naskh,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val ManropeFamily = FontFamily(
    manrope(FontWeight.Normal),
    manrope(FontWeight.Medium),
    manrope(FontWeight.SemiBold),
    manrope(FontWeight.Bold),
    manrope(FontWeight.ExtraBold),
)

val NaskhFamily = FontFamily(
    naskh(FontWeight.Normal),
    naskh(FontWeight.Medium),
    naskh(FontWeight.SemiBold),
    naskh(FontWeight.Bold),
)

private val DarkColors = darkColorScheme(
    primary = Gold,
    onPrimary = DeepGreen,
    primaryContainer = GreenSurfaceHigh,
    onPrimaryContainer = Cream,
    secondary = GoldBright,
    onSecondary = DeepGreen,
    background = DeepGreen,
    onBackground = Cream,
    surface = DeepGreenAlt,
    onSurface = Cream,
    surfaceVariant = GreenSurface,
    onSurfaceVariant = CreamDim,
    outline = Gold.copy(alpha = 0.4f),
    error = MistakeRed,
)

private val LightColors = lightColorScheme(
    primary = DeepGreen,
    onPrimary = Cream,
    primaryContainer = Gold.copy(alpha = 0.25f),
    onPrimaryContainer = DeepGreen,
    secondary = Gold,
    onSecondary = DeepGreen,
    background = Cream,
    onBackground = InkOnCream,
    surface = Color.White,
    onSurface = InkOnCream,
    surfaceVariant = CreamDim,
    onSurfaceVariant = InkOnCream.copy(alpha = 0.75f),
    outline = DeepGreen.copy(alpha = 0.3f),
    error = MistakeRed,
)

@Composable
fun HifzTheme(darkMode: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkMode) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = hifzTypography(),
        content = content,
    )
}
