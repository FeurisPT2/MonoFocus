package com.monofocus.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class MonoFocusStatusColors(
    val emerald: Color,
    val emeraldContainer: Color,
    val emeraldBorder: Color,
    val amber: Color,
    val amberContainer: Color,
    val amberBorder: Color,
    val crimson: Color,
    val crimsonContainer: Color,
    val crimsonBorder: Color,
)

object MonoFocusRadii {
    val Hero = 24.dp
    val Card = 18.dp
    val Inner = 12.dp
    val Small = 10.dp
    val Badge = 6.dp
}

private val DarkStatusColors = MonoFocusStatusColors(
    emerald = Color(0xFF43E5A0),
    emeraldContainer = Color(0xFF0A291E),
    emeraldBorder = Color(0xFF43E5A0).copy(alpha = 0.35f),
    amber = Color(0xFFFBBF24),
    amberContainer = Color(0xFF2D2006),
    amberBorder = Color(0xFFFBBF24).copy(alpha = 0.38f),
    crimson = Color(0xFFF87171),
    crimsonContainer = Color(0xFF311012),
    crimsonBorder = Color(0xFFF87171).copy(alpha = 0.38f),
)

private val LightStatusColors = MonoFocusStatusColors(
    emerald = Color(0xFF047857),
    emeraldContainer = Color(0xFFD1FAE5),
    emeraldBorder = Color(0xFF047857).copy(alpha = 0.35f),
    amber = Color(0xFFB45309),
    amberContainer = Color(0xFFFEF3C7),
    amberBorder = Color(0xFFB45309).copy(alpha = 0.38f),
    crimson = Color(0xFFB91C1C),
    crimsonContainer = Color(0xFFFEE2E2),
    crimsonBorder = Color(0xFFB91C1C).copy(alpha = 0.38f),
)

private val MonoDarkColorScheme = darkColorScheme(
    primary = Color(0xFF43E5A0),
    onPrimary = Color(0xFF072518),
    primaryContainer = Color(0xFF164435),
    onPrimaryContainer = Color(0xFFC2FFE3),
    secondary = Color(0xFFA9C6BA),
    onSecondary = Color(0xFF11291F),
    secondaryContainer = Color(0xFF204738),
    onSecondaryContainer = Color(0xFFADF6D4),
    background = Color(0xFF0B1010),
    onBackground = Color(0xFFF5FAF7),
    surface = Color(0xFF101717),
    onSurface = Color(0xFFF5FAF7),
    surfaceVariant = Color(0xFF1D2926),
    onSurfaceVariant = Color(0xFFADC1B9),
    surfaceContainerLowest = Color(0xFF080D0D),
    surfaceContainerLow = Color(0xFF141D1B),
    surfaceContainer = Color(0xFF1A2523),
    surfaceContainerHigh = Color(0xFF22302D),
    surfaceContainerHighest = Color(0xFF303F3B),
    outline = Color(0xFF82978F),
    outlineVariant = Color(0xFF2B3936),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
)

private val MonoLightColorScheme = lightColorScheme(
    primary = Color(0xFF047857),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064B35),
    secondary = Color(0xFF406457),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF08553C),
    background = Color(0xFFF5FAF7),
    onBackground = Color(0xFF0B1010),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0B1010),
    surfaceVariant = Color(0xFFE7F1EC),
    onSurfaceVariant = Color(0xFF496158),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFECF5F0),
    surfaceContainerHigh = Color(0xFFE2EFE8),
    surfaceContainerHighest = Color(0xFFD6E7DE),
    outline = Color(0xFF71867D),
    outlineVariant = Color(0xFFD9E6DF),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
)

private val MonoShapes = Shapes(
    small = RoundedCornerShape(MonoFocusRadii.Small),
    medium = RoundedCornerShape(MonoFocusRadii.Card),
    large = RoundedCornerShape(MonoFocusRadii.Hero),
)

private val MonoTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
    ),
)

val LocalMonoFocusStatusColors = staticCompositionLocalOf { DarkStatusColors }

object MonoFocusThemeDefaults {
    val statusColors: MonoFocusStatusColors
        @Composable get() = LocalMonoFocusStatusColors.current
}

@Composable
fun MonoFocusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) MonoDarkColorScheme else MonoLightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalMonoFocusStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = MonoShapes,
            typography = MonoTypography,
            content = content,
        )
    }
}
