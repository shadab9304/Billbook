package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LedgerSemanticColors(
    val credit: Color,
    val creditSoft: Color,
    val debit: Color,
    val debitSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val gold: Color,
    val goldSoft: Color
)

private val LightSemanticColors = LedgerSemanticColors(
    credit = LedgerGreen,
    creditSoft = LedgerGreenSoft,
    debit = LedgerRed,
    debitSoft = LedgerRedSoft,
    warning = LedgerAmber,
    warningSoft = LedgerAmberSoft,
    gold = BrandGold,
    goldSoft = BrandGoldContainer
)

private val DarkSemanticColors = LedgerSemanticColors(
    credit = LedgerGreenLight,
    creditSoft = LedgerGreenDarkSoft,
    debit = LedgerRedLight,
    debitSoft = LedgerRedDarkSoft,
    warning = LedgerAmberLight,
    warningSoft = LedgerAmberDarkSoft,
    gold = BrandGoldBright,
    goldSoft = Color(0xFF332609)
)

val LocalLedgerColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = BrandTealDeep,
    onPrimary = Color.White,
    primaryContainer = BrandTealContainer,
    onPrimaryContainer = BrandTealDeep,
    secondary = BrandGold,
    onSecondary = Color.White,
    secondaryContainer = BrandGoldContainer,
    onSecondaryContainer = Color(0xFF3E2900),
    tertiary = BrandTealLight,
    onTertiary = Color.White,
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceCardLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceMutedLight,
    outline = OutlineLight,
    error = LedgerRed,
    onError = Color.White,
    errorContainer = LedgerRedSoft,
    onErrorContainer = LedgerRed
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5AD2D6),
    onPrimary = BrandTealDarkContainer,
    primaryContainer = BrandTeal,
    onPrimaryContainer = Color(0xFFE0F7F7),
    secondary = BrandGoldBright,
    onSecondary = Color(0xFF2D1E00),
    secondaryContainer = Color(0xFF473308),
    onSecondaryContainer = BrandGoldContainer,
    tertiary = LedgerGreenLight,
    onTertiary = Color(0xFF003822),
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceCardDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceMutedDark,
    outline = OutlineDark,
    error = LedgerRedLight,
    onError = Color(0xFF450A0A),
    errorContainer = LedgerRedDarkSoft,
    onErrorContainer = LedgerRedLight
)

@Composable
fun CableKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semantic = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalLedgerColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CableKhataTypography,
            content = content
        )
    }
}
