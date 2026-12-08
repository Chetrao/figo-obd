package com.chetrao.figoobd.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class Spacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    /** Widest a column of reading content gets on tablets. */
    val readingWidth: Dp = 720.dp,
)

val LocalSpacing = staticCompositionLocalOf { Spacing() }

internal val CarPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * App theme. No dynamic colour: the traffic-light meaning and brand teal must look the
 * same on every phone.
 */
@Composable
fun CarPulseTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalStatusColors provides if (darkTheme) DarkStatus else LightStatus,
        LocalSpacing provides Spacing(),
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = CarPulseTypography,
            shapes = CarPulseShapes,
            content = content,
        )
    }
}

/** Shorthand: `CarPulse.status.good`, `CarPulse.spacing.lg`. */
object CarPulse {
    val status: StatusColors @Composable @ReadOnlyComposable get() = LocalStatusColors.current
    val spacing: Spacing @Composable @ReadOnlyComposable get() = LocalSpacing.current
}
