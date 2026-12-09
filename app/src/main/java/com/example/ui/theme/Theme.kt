package com.example.ui.theme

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
data class TerminalColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val card: Color,
    val cardElevated: Color,
    val inputBg: Color,
    val border: Color,
    val borderSubtle: Color,
    val gold: Color,
    val goldContainer: Color,
    val goldText: Color,
    val buy: Color,
    val buyText: Color,
    val buyContainer: Color,
    val buyBorder: Color,
    val sell: Color,
    val sellText: Color,
    val sellContainer: Color,
    val sellBorder: Color,
    val standby: Color,
    val standbyText: Color,
    val standbyContainer: Color,
    val standbyBorder: Color,
    val info: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
)

private val DarkTerminalColors = TerminalColors(
    isDark = true,
    background = ObsidianBg,
    surface = ObsidianSurface,
    card = ObsidianCard,
    cardElevated = ObsidianCardElevated,
    inputBg = ObsidianInputGlass,
    border = ObsidianBorder,
    borderSubtle = ObsidianBorderSubtle,
    gold = ElectricGold,
    goldContainer = BullionGoldMutedDark,
    goldText = BullionGold,
    buy = EmeraldBuy,
    buyText = EmeraldBuyBright,
    buyContainer = EmeraldBuyContainerDark,
    buyBorder = EmeraldBuyBorderDark,
    sell = CrimsonSell,
    sellText = CrimsonSellBright,
    sellContainer = CrimsonSellContainerDark,
    sellBorder = CrimsonSellBorderDark,
    standby = AmberStandby,
    standbyText = AmberStandbyBright,
    standbyContainer = AmberStandbyContainerDark,
    standbyBorder = AmberStandbyBorderDark,
    info = CyanInfoDark,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textMuted = DarkTextMuted
)

private val LightTerminalColors = TerminalColors(
    isDark = false,
    background = DaylightBg,
    surface = DaylightSurface,
    card = DaylightCard,
    cardElevated = DaylightCardElevated,
    inputBg = DaylightBg,
    border = DaylightBorder,
    borderSubtle = DaylightBorderSubtle,
    gold = ElectricGold,
    goldContainer = BullionGoldMutedLight,
    goldText = BullionGoldDarkText,
    buy = EmeraldBuy,
    buyText = EmeraldBuyDeep,
    buyContainer = EmeraldBuyContainerLight,
    buyBorder = EmeraldBuyBorderLight,
    sell = CrimsonSell,
    sellText = CrimsonSellDeep,
    sellContainer = CrimsonSellContainerLight,
    sellBorder = CrimsonSellBorderLight,
    standby = AmberStandby,
    standbyText = AmberStandbyDeep,
    standbyContainer = AmberStandbyContainerLight,
    standbyBorder = AmberStandbyBorderLight,
    info = CyanInfoLight,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textMuted = LightTextMuted
)

val LocalTerminalColors = staticCompositionLocalOf { DarkTerminalColors }

private val XautDarkColorScheme = darkColorScheme(
    primary = ElectricGold,
    onPrimary = OnBullionGold,
    primaryContainer = BullionGoldMutedDark,
    onPrimaryContainer = BullionGold,
    secondary = EmeraldBuy,
    onSecondary = ObsidianBg,
    secondaryContainer = EmeraldBuyContainerDark,
    onSecondaryContainer = EmeraldBuyBright,
    tertiary = AmberStandby,
    onTertiary = ObsidianBg,
    tertiaryContainer = AmberStandbyContainerDark,
    onTertiaryContainer = AmberStandbyBright,
    error = CrimsonSell,
    onError = DarkTextPrimary,
    errorContainer = CrimsonSellContainerDark,
    onErrorContainer = CrimsonSellBright,
    background = ObsidianBg,
    onBackground = DarkTextPrimary,
    surface = ObsidianSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = DarkTextSecondary,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSubtle
)

private val XautLightColorScheme = lightColorScheme(
    primary = BullionGoldDeep,
    onPrimary = DaylightSurface,
    primaryContainer = BullionGoldMutedLight,
    onPrimaryContainer = BullionGoldDarkText,
    secondary = EmeraldBuyDeep,
    onSecondary = DaylightSurface,
    secondaryContainer = EmeraldBuyContainerLight,
    onSecondaryContainer = EmeraldBuyDeep,
    tertiary = AmberStandbyDeep,
    onTertiary = DaylightSurface,
    tertiaryContainer = AmberStandbyContainerLight,
    onTertiaryContainer = AmberStandbyDeep,
    error = CrimsonSellDeep,
    onError = DaylightSurface,
    errorContainer = CrimsonSellContainerLight,
    onErrorContainer = CrimsonSellDeep,
    background = DaylightBg,
    onBackground = LightTextPrimary,
    surface = DaylightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = DaylightCardElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = DaylightBorder,
    outlineVariant = DaylightBorderSubtle
)

private val XautShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun XautSignalTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val terminalColors = if (darkTheme) DarkTerminalColors else LightTerminalColors
    val colorScheme = if (darkTheme) XautDarkColorScheme else XautLightColorScheme

    CompositionLocalProvider(LocalTerminalColors provides terminalColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = XautTypography,
            shapes = XautShapes,
            content = content
        )
    }
}
