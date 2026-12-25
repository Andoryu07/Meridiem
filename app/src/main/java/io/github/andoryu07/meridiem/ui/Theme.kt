package io.github.andoryu07.meridiem.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.data.ThemeMode

@Immutable
data class Tones(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val raised: Color,
    val ink: Color,
    val muted: Color,
    val hairline: Color,
    val late: Color,
)

private val LightTones = Tones(
    dark = false,
    bg = Color(0xFFEDF1F7),
    surface = Color(0xFFFFFFFF),
    raised = Color(0xFFDFE5EF),
    ink = Color(0xFF1B2145),
    muted = Color(0xFF5D6685),
    hairline = Color(0xFFD5DCE8),
    late = Color(0xFFBF2431),
)

private val DarkTones = Tones(
    dark = true,
    bg = Color(0xFF0F1220),
    surface = Color(0xFF191D30),
    raised = Color(0xFF262C45),
    ink = Color(0xFFE9ECF8),
    muted = Color(0xFF9AA3C2),
    hairline = Color(0xFF2B3150),
    late = Color(0xFFFF8A80),
)

val LocalTones = staticCompositionLocalOf { LightTones }

val TimeBand.brush: Brush get() = Brush.verticalGradient(listOf(Color(colors.top), Color(colors.bottom)))
val TimeBand.ink: Color get() = Color(colors.ink)
val TimeBand.solid: Color get() = Color(SkyColors.mix(colors.top, colors.bottom, 0.5f))

@Composable
fun TimeBand.textColor(): Color = Color(if (LocalTones.current.dark) colors.onDark else colors.onLight)

@OptIn(ExperimentalTextApi::class)
private fun face(weight: Int, width: Float, optical: Float) = Font(
    R.font.bricolage,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.width(width),
        FontVariation.Setting("opsz", optical),
    ),
)

private val Body = FontFamily(face(400, 100f, 14f), face(500, 100f, 14f), face(600, 100f, 14f), face(700, 100f, 14f))

/** Condensed, for headings and clock times. */
val Narrow = FontFamily(face(500, 82f, 24f), face(600, 82f, 24f), face(700, 80f, 48f), face(800, 80f, 72f))

private fun style(family: FontFamily, weight: Int, size: TextUnit, line: TextUnit) =
    TextStyle(fontFamily = family, fontWeight = FontWeight(weight), fontSize = size, lineHeight = line)

private val Type = Typography(
    displayLarge = style(Narrow, 800, 44.sp, 46.sp),
    displayMedium = style(Narrow, 800, 34.sp, 38.sp),
    displaySmall = style(Narrow, 700, 28.sp, 32.sp),
    headlineLarge = style(Narrow, 700, 28.sp, 32.sp),
    headlineMedium = style(Narrow, 700, 24.sp, 28.sp),
    headlineSmall = style(Narrow, 700, 21.sp, 26.sp),
    titleLarge = style(Narrow, 700, 20.sp, 25.sp),
    titleMedium = style(Body, 600, 16.sp, 22.sp),
    titleSmall = style(Body, 600, 14.sp, 20.sp),
    bodyLarge = style(Body, 500, 16.sp, 22.sp),
    bodyMedium = style(Body, 400, 14.sp, 20.sp),
    bodySmall = style(Body, 400, 13.sp, 18.sp),
    labelLarge = style(Body, 600, 14.sp, 20.sp),
    labelMedium = style(Body, 600, 13.sp, 16.sp),
    labelSmall = style(Body, 600, 11.sp, 14.sp),
)

@Composable
fun MeridiemTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val t = if (dark) DarkTones else LightTones
    val base = if (dark) darkColorScheme() else lightColorScheme()
    CompositionLocalProvider(LocalTones provides t) {
        MaterialTheme(
            colorScheme = base.copy(
                primary = t.ink, onPrimary = t.bg,
                primaryContainer = t.raised, onPrimaryContainer = t.ink,
                secondary = t.ink, onSecondary = t.bg,
                secondaryContainer = t.raised, onSecondaryContainer = t.ink,
                tertiary = t.ink, onTertiary = t.bg,
                tertiaryContainer = t.raised, onTertiaryContainer = t.ink,
                background = t.bg, onBackground = t.ink,
                surface = t.surface, onSurface = t.ink,
                surfaceVariant = t.raised, onSurfaceVariant = t.muted,
                surfaceContainerLowest = t.surface, surfaceContainerLow = t.surface,
                surfaceContainer = t.surface, surfaceContainerHigh = t.surface,
                surfaceContainerHighest = t.raised,
                outline = t.muted, outlineVariant = t.hairline,
                error = t.late, onError = t.bg,
            ),
            typography = Type,
            content = content,
        )
    }
}
