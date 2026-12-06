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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshat.staffregister.R

/*
 * The "Bahi khata" look (Phase U1): ledger red and gold on cream paper, like the red cloth account
 * books a munim keeps. Titles and money are set in Fraunces, everything else in Inter. Both fonts
 * are bundled (res/font, SIL Open Font License; see docs/licenses) so they work offline.
 */

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun fraunces(weight: Int) = Font(
    R.font.fraunces,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.Setting("opsz", 48f))
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun inter(weight: Int) = Font(
    R.font.inter,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

/** Titles and money. */
val Fraunces = FontFamily(fraunces(400), fraunces(500), fraunces(600), fraunces(700))

/** Everything else. */
val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700))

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
    Color(0xFFF8EBC8), Color(0xFF6B4A00)
)
private val DarkStatus = StatusColors(
    Color(0xFF1B3526), Color(0xFF86D9A6),
    Color(0xFF47201F), Color(0xFFFF9F92),
    Color(0xFF443514), Color(0xFFF2D27A)
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

/**
 * Colours of the look that Material has no slot for: the red header with its gold rule, the ruled
 * lines of the ledger, and money coming in or going out.
 */
@Immutable
data class LedgerColors(
    val header: Color,
    val onHeader: Color,
    val onHeaderDim: Color,
    val gold: Color,
    val goldBright: Color,
    val rule: Color,
    val paper: Color,
    val moneyIn: Color,
    val moneyOut: Color,
    val navBar: Color,
    val navIndicator: Color,
    val glow: Color
)

private val LightLedger = LedgerColors(
    header = Color(0xFF7F1D1D),
    onHeader = Color(0xFFFBF6EC),
    onHeaderDim = Color(0xFFE8C9B6),
    gold = Color(0xFFD4A24C),
    goldBright = Color(0xFFE9BC63),
    rule = Color(0xFFE7DCC8),
    paper = Color(0xFFFFFDF8),
    moneyIn = Color(0xFF1F6B3A),
    moneyOut = Color(0xFF9B2626),
    navBar = Color(0xFFF3EADA),
    navIndicator = Color(0xFFEBD3C1),
    glow = Color(0xFFF6E3B4)
)

private val DarkLedger = LedgerColors(
    header = Color(0xFF3D1111),
    onHeader = Color(0xFFF6E7CF),
    onHeaderDim = Color(0xFFC9A994),
    gold = Color(0xFFB8873A),
    goldBright = Color(0xFFE9BC63),
    rule = Color(0xFF2E231C),
    paper = Color(0xFF221915),
    moneyIn = Color(0xFF86D9A6),
    moneyOut = Color(0xFFFF9F92),
    navBar = Color(0xFF1E1612),
    navIndicator = Color(0xFF4A2A14),
    glow = Color(0xFF4A3410)
)

val LocalLedgerColors = staticCompositionLocalOf { LightLedger }

private val LightColors = lightColorScheme(
    primary = Color(0xFF7F1D1D), onPrimary = Color(0xFFFBF6EC),
    primaryContainer = Color(0xFFF1DCCB), onPrimaryContainer = Color(0xFF5C1414),
    secondary = Color(0xFF8A5A1E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E3B4), onSecondaryContainer = Color(0xFF4A3108),
    tertiary = Color(0xFF1F6B3A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCF2E3), onTertiaryContainer = Color(0xFF14663A),
    background = Color(0xFFFBF6EC), onBackground = Color(0xFF2B1D14),
    surface = Color(0xFFFBF6EC), onSurface = Color(0xFF2B1D14),
    surfaceVariant = Color(0xFFF1E7D6), onSurfaceVariant = Color(0xFF6E5A4A),
    outline = Color(0xFFA8927C), outlineVariant = Color(0xFFE4D6BE),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFFBE0E0), onErrorContainer = Color(0xFF9A1B1B),
    inverseSurface = Color(0xFF2B1D14), inverseOnSurface = Color(0xFFFBF6EC),
    inversePrimary = Color(0xFFE9BC63),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFFFFFDF8), surfaceContainerLow = Color(0xFFFFFDF8),
    surfaceContainer = Color(0xFFFFFDF8), surfaceContainerHigh = Color(0xFFFFFBF3),
    surfaceContainerHighest = Color(0xFFF3EADA)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE9BC63), onPrimary = Color(0xFF2B1408),
    primaryContainer = Color(0xFF4A2A14), onPrimaryContainer = Color(0xFFF6E3B4),
    secondary = Color(0xFFE2C08A), onSecondary = Color(0xFF2B1A06),
    secondaryContainer = Color(0xFF4A3410), onSecondaryContainer = Color(0xFFF6E3B4),
    tertiary = Color(0xFF86D9A6), onTertiary = Color(0xFF0B2E18),
    tertiaryContainer = Color(0xFF1B3526), onTertiaryContainer = Color(0xFFB9F0CD),
    background = Color(0xFF16100D), onBackground = Color(0xFFF3E9DA),
    surface = Color(0xFF16100D), onSurface = Color(0xFFF3E9DA),
    surfaceVariant = Color(0xFF2A201A), onSurfaceVariant = Color(0xFFB8A48F),
    outline = Color(0xFF7A6656), outlineVariant = Color(0xFF33271F),
    error = Color(0xFFFF9F92), onError = Color(0xFF4A0F0F),
    errorContainer = Color(0xFF47201F), onErrorContainer = Color(0xFFFFD9D3),
    inverseSurface = Color(0xFFF3E9DA), inverseOnSurface = Color(0xFF2B1D14),
    inversePrimary = Color(0xFF7F1D1D),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFF120C0A), surfaceContainerLow = Color(0xFF1E1612),
    surfaceContainer = Color(0xFF221915), surfaceContainerHigh = Color(0xFF271D18),
    surfaceContainerHighest = Color(0xFF2E231C)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

private fun TextStyle.serif(weight: FontWeight = FontWeight.SemiBold) =
    copy(fontFamily = Fraunces, fontWeight = weight, letterSpacing = 0.sp)

private fun TextStyle.sans() = copy(fontFamily = Inter)

private val AppTypography = Typography().let { b ->
    Typography(
        displayLarge = b.displayLarge.serif(),
        displayMedium = b.displayMedium.serif(),
        displaySmall = b.displaySmall.serif(),
        headlineLarge = b.headlineLarge.serif(),
        headlineMedium = b.headlineMedium.serif(),
        headlineSmall = b.headlineSmall.serif(),
        titleLarge = b.titleLarge.serif(),
        titleMedium = b.titleMedium.sans().copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
        titleSmall = b.titleSmall.sans().copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = b.bodyLarge.sans().copy(letterSpacing = 0.sp),
        bodyMedium = b.bodyMedium.sans().copy(fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = 0.sp),
        bodySmall = b.bodySmall.sans().copy(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
        labelLarge = b.labelLarge.sans().copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = 0.sp),
        labelMedium = b.labelMedium.sans().copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.2.sp),
        labelSmall = b.labelSmall.sans().copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.4.sp)
    )
}

/** Money shown large: Fraunces, figures all the same width so totals line up. */
val MoneyStyle = TextStyle(
    fontFamily = Fraunces,
    fontWeight = FontWeight.SemiBold,
    fontFeatureSettings = "tnum"
)

@Composable
fun StaffTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalStatusColors provides if (darkTheme) DarkStatus else LightStatus,
        LocalLedgerColors provides if (darkTheme) DarkLedger else LightLedger
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = AppShapes,
            typography = AppTypography,
            content = content
        )
    }
}
