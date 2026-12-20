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
    val Hero = 20.dp
    val Card = 16.dp
    val Inner = 12.dp
    val Small = 10.dp
    val Badge = 6.dp
}

private val DarkStatusColors = MonoFocusStatusColors(
    emerald = Color(0xFF34D399),
    emeraldContainer = Color(0xFF0A291E),
    emeraldBorder = Color(0xFF34D399).copy(alpha = 0.35f),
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
    primary = Color(0xFFF4F4F5),
    onPrimary = Color(0xFF09090B),
    primaryContainer = Color(0xFF27272A),
    onPrimaryContainer = Color(0xFFF4F4F5),
    secondary = Color(0xFFA1A1AA),
    onSecondary = Color(0xFF09090B),
    secondaryContainer = Color(0xFF1F1F23),
    onSecondaryContainer = Color(0xFFE4E4E7),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF4F4F5),
    surface = Color(0xFF09090B),
    onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF141417),
    onSurfaceVariant = Color(0xFFA1A1AA),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF111113),
    surfaceContainer = Color(0xFF18181B),
    surfaceContainerHigh = Color(0xFF1F1F23),
    surfaceContainerHighest = Color(0xFF27272A),
    outline = Color(0xFF3F3F46),
    outlineVariant = Color(0xFF27272A),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
)

private val MonoLightColorScheme = lightColorScheme(
    primary = Color(0xFF111113),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E4E7),
    onPrimaryContainer = Color(0xFF111113),
    secondary = Color(0xFF52525B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF4F4F5),
    onSecondaryContainer = Color(0xFF18181B),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF111113),
    surface = Color(0xFFFAFAFA),
    onSurface = Color(0xFF111113),
    surfaceVariant = Color(0xFFF0F0F2),
    onSurfaceVariant = Color(0xFF52525B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F4F5),
    surfaceContainer = Color(0xFFEEEEF0),
    surfaceContainerHigh = Color(0xFFE4E4E7),
    surfaceContainerHighest = Color(0xFFD4D4D8),
    outline = Color(0xFFD4D4D8),
    outlineVariant = Color(0xFFE4E4E7),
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
        fontSize = 12.sp,
        lineHeight = 16.sp,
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
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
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
