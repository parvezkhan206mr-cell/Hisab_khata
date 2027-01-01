package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LedgerExtendedColors(
    val income: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val cardBorder: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color
)

private val LightExtendedColors = LedgerExtendedColors(
    income = BrightEmerald,
    incomeContainer = SoftMint,
    onIncomeContainer = DeepMintInk,
    expense = WarmCoral,
    expenseContainer = SoftCoral,
    onExpenseContainer = DeepCoralInk,
    warning = WarmAmber,
    warningContainer = SoftAmber,
    cardBorder = HairlineBorderLight,
    heroGradientStart = Color(0xFF0A4D38),
    heroGradientEnd = Color(0xFF0F7657)
)

private val DarkExtendedColors = LedgerExtendedColors(
    income = DarkEmerald,
    incomeContainer = DarkEmeraldContainer,
    onIncomeContainer = Color(0xFFA7F3D0),
    expense = DarkCoral,
    expenseContainer = DarkCoralContainer,
    onExpenseContainer = Color(0xFFFECDD3),
    warning = DarkAmber,
    warningContainer = DarkAmberContainer,
    cardBorder = DarkBorder,
    heroGradientStart = Color(0xFF09392B),
    heroGradientEnd = Color(0xFF0E5E46)
)

val LocalLedgerColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = Color.White,
    primaryContainer = SoftMint,
    onPrimaryContainer = DeepMintInk,
    secondary = BrightEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6F4EF),
    onSecondaryContainer = DeepMintInk,
    tertiary = WarmAmber,
    onTertiary = Color.White,
    background = PaperCanvas,
    onBackground = SlateInk,
    surface = CardWhite,
    onSurface = SlateInk,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    outline = HairlineBorderLight,
    error = WarmCoral,
    onError = Color.White,
    errorContainer = SoftCoral,
    onErrorContainer = DeepCoralInk
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmerald,
    onPrimary = Color(0xFF022C22),
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFF6EE7B7),
    onSecondary = Color(0xFF022C22),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = DarkAmber,
    onTertiary = Color(0xFF451A03),
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = DarkCoral,
    onError = Color(0xFF4C0519),
    errorContainer = DarkCoralContainer,
    onErrorContainer = Color(0xFFFECDD3)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HisabKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    business: Boolean = false,
    content: @Composable () -> Unit
) {
    val base = if (darkTheme) DarkColorScheme else LightColorScheme
    val accents = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val colorScheme = when {
        !business -> base
        darkTheme -> base.copy(
            primary = Color(0xFF9DCBFF), onPrimary = Color(0xFF002C52),
            primaryContainer = Color(0xFF163F69), onPrimaryContainer = Color(0xFFD8EAFF),
            secondaryContainer = Color(0xFF163F69), onSecondaryContainer = Color(0xFFD8EAFF)
        )
        else -> base.copy(
            primary = Color(0xFF174E90), onPrimary = Color.White,
            primaryContainer = Color(0xFFDBEBFF), onPrimaryContainer = Color(0xFF0D3568),
            secondaryContainer = Color(0xFFE1EEFF), onSecondaryContainer = Color(0xFF0D3568)
        )
    }
    val extendedColors = if (!business) accents else accents.copy(
        heroGradientStart = Color(0xFF102C54),
        heroGradientEnd = Color(0xFF175C9C)
    )

    CompositionLocalProvider(LocalLedgerColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
