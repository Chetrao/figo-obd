package com.chetrao.figoobd.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.chetrao.figoobd.core.designsystem.R

/** Barlow for reading, Barlow Semi Condensed for headings and numbers. Both SIL OFL. */
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_semicondensed_medium, FontWeight.Medium),
    Font(R.font.barlow_semicondensed_bold, FontWeight.Bold),
)

private fun head(size: Int, line: Int, weight: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = BarlowCondensed, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, track: Double = 0.0) =
    TextStyle(fontFamily = Barlow, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.em)

internal val CarPulseTypography = Typography(
    displayLarge = head(56, 60),
    displayMedium = head(44, 48),
    displaySmall = head(36, 40),
    headlineLarge = head(32, 38),
    headlineMedium = head(28, 34),
    headlineSmall = head(24, 30),
    titleLarge = head(22, 28),
    titleMedium = head(18, 24, FontWeight.Medium),
    titleSmall = body(15, 20, FontWeight.SemiBold),
    bodyLarge = body(17, 24),
    bodyMedium = body(15, 22),
    bodySmall = body(13, 18),
    labelLarge = body(15, 20, FontWeight.SemiBold),
    labelMedium = body(13, 16, FontWeight.Medium, 0.01),
    labelSmall = body(12, 16, FontWeight.Medium, 0.02),
)

/** Big live numbers: tabular figures so values don't jitter as they change. */
val MetricValueStyle = TextStyle(
    fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold,
    fontSize = 30.sp, lineHeight = 34.sp, fontFeatureSettings = "tnum",
)
val MetricValueLargeStyle = MetricValueStyle.copy(fontSize = 52.sp, lineHeight = 56.sp)
