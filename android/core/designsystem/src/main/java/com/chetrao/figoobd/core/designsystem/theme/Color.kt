package com.chetrao.figoobd.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand palette. Teal and ember come from the web app (--spd #0f8b8d, --rpm #f0581f),
// the dark surfaces from its instrument cluster (#161b20). Teal is darkened in light mode
// so text on it passes 4.5:1.
private object Palette {
    val Teal10 = Color(0xFF002021)
    val Teal20 = Color(0xFF003738)
    val Teal30 = Color(0xFF004F51)
    val Teal40 = Color(0xFF0B6F71)
    val Teal80 = Color(0xFF7AD3D2)
    val Teal90 = Color(0xFFC9EEED)

    val Ember30 = Color(0xFF7A2600)
    val Ember40 = Color(0xFFB23C0A)
    val Ember80 = Color(0xFFFFB597)
    val Ember90 = Color(0xFFFFDBCD)

    val Slate10 = Color(0xFF0F1316)
    val Slate15 = Color(0xFF161B20)
    val Slate20 = Color(0xFF1E252B)
    val Slate25 = Color(0xFF262E35)
    val Slate30 = Color(0xFF323B43)
    val Slate50 = Color(0xFF5E6A74)
    val Slate60 = Color(0xFF7A8690)
    val Slate80 = Color(0xFFBAC4CC)
    val Slate90 = Color(0xFFDCE2E7)
    val Slate95 = Color(0xFFEEF1F3)
    val Slate98 = Color(0xFFF7F9FA)
}

internal val LightColors = lightColorScheme(
    primary = Palette.Teal40,
    onPrimary = Color.White,
    primaryContainer = Palette.Teal90,
    onPrimaryContainer = Palette.Teal10,
    secondary = Palette.Slate50,
    onSecondary = Color.White,
    secondaryContainer = Palette.Slate90,
    onSecondaryContainer = Palette.Slate15,
    tertiary = Palette.Ember40,
    onTertiary = Color.White,
    tertiaryContainer = Palette.Ember90,
    onTertiaryContainer = Palette.Ember30,
    background = Palette.Slate95,
    onBackground = Palette.Slate15,
    surface = Palette.Slate98,
    onSurface = Palette.Slate15,
    surfaceVariant = Palette.Slate90,
    onSurfaceVariant = Color(0xFF424C54),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Palette.Slate98,
    surfaceContainerHigh = Color(0xFFE6EAED),
    surfaceContainerHighest = Palette.Slate90,
    outline = Color(0xFF727D86),
    outlineVariant = Color(0xFFC6CDD3),
    error = Color(0xFFB3261E),
    onError = Color.White,
)

internal val DarkColors = darkColorScheme(
    primary = Palette.Teal80,
    onPrimary = Palette.Teal20,
    primaryContainer = Palette.Teal30,
    onPrimaryContainer = Palette.Teal90,
    secondary = Palette.Slate80,
    onSecondary = Palette.Slate20,
    secondaryContainer = Palette.Slate30,
    onSecondaryContainer = Palette.Slate90,
    tertiary = Palette.Ember80,
    onTertiary = Palette.Ember30,
    tertiaryContainer = Palette.Ember30,
    onTertiaryContainer = Palette.Ember90,
    background = Palette.Slate10,
    onBackground = Palette.Slate90,
    surface = Palette.Slate10,
    onSurface = Palette.Slate90,
    surfaceVariant = Palette.Slate25,
    onSurfaceVariant = Palette.Slate80,
    surfaceContainerLowest = Color(0xFF0A0D10),
    surfaceContainerLow = Palette.Slate15,
    surfaceContainer = Palette.Slate15,
    surfaceContainerHigh = Palette.Slate20,
    surfaceContainerHighest = Palette.Slate25,
    outline = Palette.Slate60,
    outlineVariant = Palette.Slate30,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

/** Traffic-light colours. Separate from M3 error so "Needs attention" never looks like an app error. */
@Immutable
data class StatusColors(
    val good: Color, val onGood: Color, val goodContainer: Color, val onGoodContainer: Color,
    val watch: Color, val onWatch: Color, val watchContainer: Color, val onWatchContainer: Color,
    val bad: Color, val onBad: Color, val badContainer: Color, val onBadContainer: Color,
    val unknown: Color, val unknownContainer: Color, val onUnknownContainer: Color,
)

internal val LightStatus = StatusColors(
    good = Color(0xFF1B7A43), onGood = Color.White,
    goodContainer = Color(0xFFD5F2DF), onGoodContainer = Color(0xFF07391C),
    watch = Color(0xFF8C5A00), onWatch = Color.White,
    watchContainer = Color(0xFFFFE6B3), onWatchContainer = Color(0xFF3D2700),
    bad = Color(0xFFB3261E), onBad = Color.White,
    badContainer = Color(0xFFFADCD8), onBadContainer = Color(0xFF4A0E0A),
    unknown = Color(0xFF6B757D), unknownContainer = Color(0xFFE3E7EA), onUnknownContainer = Color(0xFF2B3238),
)

internal val DarkStatus = StatusColors(
    good = Color(0xFF74D69C), onGood = Color(0xFF00391B),
    goodContainer = Color(0xFF123A24), onGoodContainer = Color(0xFFB8F0CC),
    watch = Color(0xFFF5C063), onWatch = Color(0xFF412C00),
    watchContainer = Color(0xFF3D2E0A), onWatchContainer = Color(0xFFFFE1A6),
    bad = Color(0xFFFF8E84), onBad = Color(0xFF5C0F0A),
    badContainer = Color(0xFF4A1A16), onBadContainer = Color(0xFFFFDAD5),
    unknown = Color(0xFF9AA5AE), unknownContainer = Color(0xFF262E35), onUnknownContainer = Color(0xFFCDD5DB),
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }
