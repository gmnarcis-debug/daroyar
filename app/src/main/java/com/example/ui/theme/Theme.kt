package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private fun buildLightScheme(accent: String): ColorScheme = when (accent) {
    "OCEAN" -> lightColorScheme(
        primary = Color(0xFF0369A1),
        onPrimary = PureWhite,
        primaryContainer = Color(0xFFE0F2FE),
        onPrimaryContainer = Color(0xFF0C4A6E),
        secondary = Color(0xFFD97706),
        onSecondary = PureWhite,
        secondaryContainer = AmberContainer,
        onSecondaryContainer = OnAmberContainer,
        tertiary = TakenGreen,
        onTertiary = PureWhite,
        tertiaryContainer = TakenGreenContainer,
        onTertiaryContainer = OnTakenGreenContainer,
        error = MissedRed,
        onError = PureWhite,
        errorContainer = MissedRedContainer,
        onErrorContainer = OnMissedRedContainer,
        background = Color(0xFFF5F9FC),
        onBackground = Color(0xFF0F2230),
        surface = PureWhite,
        onSurface = Color(0xFF0F2230),
        surfaceVariant = Color(0xFFE8F1F7),
        onSurfaceVariant = Color(0xFF475C6E),
        outline = Color(0xFFCCDCE7)
    )
    "VIOLET" -> lightColorScheme(
        primary = Color(0xFF6D28D9),
        onPrimary = PureWhite,
        primaryContainer = Color(0xFFEDE9FE),
        onPrimaryContainer = Color(0xFF3B0764),
        secondary = Color(0xFFDB2777),
        onSecondary = PureWhite,
        secondaryContainer = Color(0xFFFCE7F3),
        onSecondaryContainer = Color(0xFF831843),
        tertiary = TakenGreen,
        onTertiary = PureWhite,
        tertiaryContainer = TakenGreenContainer,
        onTertiaryContainer = OnTakenGreenContainer,
        error = MissedRed,
        onError = PureWhite,
        errorContainer = MissedRedContainer,
        onErrorContainer = OnMissedRedContainer,
        background = Color(0xFFF9F7FC),
        onBackground = Color(0xFF231836),
        surface = PureWhite,
        onSurface = Color(0xFF231836),
        surfaceVariant = Color(0xFFF0EAF8),
        onSurfaceVariant = Color(0xFF5A4B70),
        outline = Color(0xFFDCD2EB)
    )
    "WARM" -> lightColorScheme(
        primary = Color(0xFFC2410C),
        onPrimary = PureWhite,
        primaryContainer = Color(0xFFFFEDD5),
        onPrimaryContainer = Color(0xFF7C2D12),
        secondary = EmeraldPrimary,
        onSecondary = PureWhite,
        secondaryContainer = MintContainer,
        onSecondaryContainer = OnMintContainer,
        tertiary = TakenGreen,
        onTertiary = PureWhite,
        tertiaryContainer = TakenGreenContainer,
        onTertiaryContainer = OnTakenGreenContainer,
        error = MissedRed,
        onError = PureWhite,
        errorContainer = MissedRedContainer,
        onErrorContainer = OnMissedRedContainer,
        background = Color(0xFFFFFAF5),
        onBackground = Color(0xFF2B1C12),
        surface = PureWhite,
        onSurface = Color(0xFF2B1C12),
        surfaceVariant = Color(0xFFF8EDE3),
        onSurfaceVariant = Color(0xFF6B5342),
        outline = Color(0xFFE7D3C2)
    )
    else -> lightColorScheme(
        primary = EmeraldPrimary,
        onPrimary = PureWhite,
        primaryContainer = MintContainer,
        onPrimaryContainer = OnMintContainer,
        secondary = SaffronAmber,
        onSecondary = PureWhite,
        secondaryContainer = AmberContainer,
        onSecondaryContainer = OnAmberContainer,
        tertiary = TakenGreen,
        onTertiary = PureWhite,
        tertiaryContainer = TakenGreenContainer,
        onTertiaryContainer = OnTakenGreenContainer,
        error = MissedRed,
        onError = PureWhite,
        errorContainer = MissedRedContainer,
        onErrorContainer = OnMissedRedContainer,
        background = WarmAlabaster,
        onBackground = TextPrimaryLight,
        surface = PureWhite,
        onSurface = TextPrimaryLight,
        surfaceVariant = SoftSurfaceVariant,
        onSurfaceVariant = TextSecondaryLight,
        outline = EmeraldOutline
    )
}

private fun buildDarkScheme(accent: String): ColorScheme = when (accent) {
    "OCEAN" -> darkColorScheme(
        primary = Color(0xFF7DD3FC),
        onPrimary = Color(0xFF082F49),
        primaryContainer = Color(0xFF0C4A6E),
        onPrimaryContainer = Color(0xFFE0F2FE),
        secondary = Color(0xFFFBBF24),
        tertiary = Color(0xFF4ADE80),
        tertiaryContainer = Color(0xFF14532D),
        onTertiaryContainer = TakenGreenContainer,
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF7F1D1D),
        onErrorContainer = MissedRedContainer,
        background = Color(0xFF0B141B),
        onBackground = Color(0xFFEAF4FB),
        surface = Color(0xFF12202B),
        onSurface = Color(0xFFEAF4FB),
        surfaceVariant = Color(0xFF1B2E3D),
        onSurfaceVariant = Color(0xFF9EB5C7),
        outline = Color(0xFF2B4254)
    )
    "VIOLET" -> darkColorScheme(
        primary = Color(0xFFC4B5FD),
        onPrimary = Color(0xFF2E1065),
        primaryContainer = Color(0xFF4C1D95),
        onPrimaryContainer = Color(0xFFEDE9FE),
        secondary = Color(0xFFF472B6),
        tertiary = Color(0xFF4ADE80),
        tertiaryContainer = Color(0xFF14532D),
        onTertiaryContainer = TakenGreenContainer,
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF7F1D1D),
        onErrorContainer = MissedRedContainer,
        background = Color(0xFF140F1E),
        onBackground = Color(0xFFF4EEFC),
        surface = Color(0xFF1F172E),
        onSurface = Color(0xFFF4EEFC),
        surfaceVariant = Color(0xFF2C2240),
        onSurfaceVariant = Color(0xFFB5A5CC),
        outline = Color(0xFF41335C)
    )
    "WARM" -> darkColorScheme(
        primary = Color(0xFFFDBA74),
        onPrimary = Color(0xFF431407),
        primaryContainer = Color(0xFF7C2D12),
        onPrimaryContainer = Color(0xFFFFEDD5),
        secondary = MintDarkPrimary,
        tertiary = Color(0xFF4ADE80),
        tertiaryContainer = Color(0xFF14532D),
        onTertiaryContainer = TakenGreenContainer,
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF7F1D1D),
        onErrorContainer = MissedRedContainer,
        background = Color(0xFF18110C),
        onBackground = Color(0xFFFCF2EA),
        surface = Color(0xFF241A13),
        onSurface = Color(0xFFFCF2EA),
        surfaceVariant = Color(0xFF33261C),
        onSurfaceVariant = Color(0xFFC9B09E),
        outline = Color(0xFF4D392B)
    )
    else -> darkColorScheme(
        primary = MintDarkPrimary,
        onPrimary = OnMintDarkPrimary,
        primaryContainer = EmeraldDeep,
        onPrimaryContainer = MintContainer,
        secondary = Color(0xFFFBBF24),
        onSecondary = Color(0xFF451A03),
        secondaryContainer = Color(0xFF78350F),
        onSecondaryContainer = AmberContainer,
        tertiary = Color(0xFF4ADE80),
        onTertiary = Color(0xFF052E16),
        tertiaryContainer = Color(0xFF14532D),
        onTertiaryContainer = TakenGreenContainer,
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
        errorContainer = Color(0xFF7F1D1D),
        onErrorContainer = MissedRedContainer,
        background = DarkTealBg,
        onBackground = TextPrimaryDark,
        surface = DarkSurface,
        onSurface = TextPrimaryDark,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = TextSecondaryDark,
        outline = DarkOutline
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun DaroYarTheme(
    darkTheme: Boolean = false,
    accentTheme: String = "EMERALD",
    fontScaleMultiplier: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) buildDarkScheme(accentTheme) else buildLightScheme(accentTheme)
    val baseDensity = LocalDensity.current
    val adjustedDensity = Density(
        density = baseDensity.density,
        fontScale = (baseDensity.fontScale * fontScaleMultiplier).coerceIn(0.85f, 1.6f)
    )
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides adjustedDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
