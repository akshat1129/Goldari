package com.akshat.staffregister.ui.theme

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Meaning colours (present / absent / half day). Each pair is a soft background and readable text. */
@Immutable
data class StatusColors(
    val presentBg: Color, val presentFg: Color,
    val absentBg: Color, val absentFg: Color,
    val halfBg: Color, val halfFg: Color
)

private val LightStatus = StatusColors(
    Color(0xFFDCF2E3), Color(0xFF14663A),
    Color(0xFFFBE0E0), Color(0xFF9A1B1B),
    Color(0xFFFBF0C8), Color(0xFF6B5200)
)
private val DarkStatus = StatusColors(
    Color(0xFF19382A), Color(0xFF7FE3A8),
    Color(0xFF4A2326), Color(0xFFFFA3A3),
    Color(0xFF4A3F14), Color(0xFFF2D66B)
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F766E), onPrimary = Color.White,
    primaryContainer = Color(0xFFD2EFEA), onPrimaryContainer = Color(0xFF0B4F4A),
    secondary = Color(0xFF4A635F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2EFEA), onSecondaryContainer = Color(0xFF0B4F4A),
    background = Color(0xFFF5F7F6), onBackground = Color(0xFF12201D),
    surface = Color(0xFFF5F7F6), onSurface = Color(0xFF12201D),
    surfaceVariant = Color(0xFFE8EEEC), onSurfaceVariant = Color(0xFF5A6B67),
    outline = Color(0xFF8A9A96), outlineVariant = Color(0xFFE2E8E6),
    error = Color(0xFFB42318), onError = Color.White,
    errorContainer = Color(0xFFFBE0E0), onErrorContainer = Color(0xFF9A1B1B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFEEF3F1)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4FD1C0), onPrimary = Color(0xFF06201C),
    primaryContainer = Color(0xFF1B3A36), onPrimaryContainer = Color(0xFFB6F0E8),
    secondary = Color(0xFFA6C4BF), onSecondary = Color(0xFF11302C),
    secondaryContainer = Color(0xFF1B3A36), onSecondaryContainer = Color(0xFFB6F0E8),
    background = Color(0xFF0D1413), onBackground = Color(0xFFE7F0EE),
    surface = Color(0xFF0D1413), onSurface = Color(0xFFE7F0EE),
    surfaceVariant = Color(0xFF243331), onSurfaceVariant = Color(0xFF9DB1AC),
    outline = Color(0xFF5E726D), outlineVariant = Color(0xFF243331),
    error = Color(0xFFFFA3A3), onError = Color(0xFF4A0F0F),
    errorContainer = Color(0xFF4A2326), onErrorContainer = Color(0xFFFFD9D9),
    surfaceContainerLowest = Color(0xFF0A100F), surfaceContainerLow = Color(0xFF121B1A),
    surfaceContainer = Color(0xFF151F1E), surfaceContainerHigh = Color(0xFF1A2625),
    surfaceContainerHighest = Color(0xFF1F2D2B)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val AppTypography = Typography().let { base ->
    base.copy(
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold)
    )
}

@Composable
fun StaffTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStatusColors provides if (darkTheme) DarkStatus else LightStatus) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = AppShapes,
            typography = AppTypography,
            content = content
        )
    }
}
