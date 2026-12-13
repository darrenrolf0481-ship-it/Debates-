package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ArenaColors(
    val sidebarBackground: Color,
    val arenaCanvas: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val border: Color,
    val borderSubtle: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val indigoAccent: Color,
    val indigoContainer: Color,
    val indigoBorder: Color,
    val agentOneAccent: Color,
    val agentOneSurface: Color,
    val agentOneBorder: Color,
    val agentOneText: Color,
    val agentTwoAccent: Color,
    val agentTwoSurface: Color,
    val agentTwoBorder: Color,
    val agentTwoText: Color,
    val moderatorAccent: Color,
    val moderatorSurface: Color,
    val moderatorBorder: Color,
    val crimsonAccent: Color,
    val crimsonAction: Color,
    val crimsonSurface: Color,
    val crimsonBorder: Color
)

private val DarkArenaColors = ArenaColors(
    sidebarBackground = ObsidianDeep,
    arenaCanvas = ObsidianCanvas,
    cardSurface = ObsidianSurface,
    cardElevated = ObsidianElevated,
    border = ObsidianBorder,
    borderSubtle = ObsidianBorderSubtle,
    inkPrimary = InkPrimary,
    inkSecondary = InkSecondary,
    inkMuted = InkMuted,
    indigoAccent = IndigoAccent,
    indigoContainer = IndigoContainer,
    indigoBorder = IndigoBorder,
    agentOneAccent = AgentOneAccent,
    agentOneSurface = AgentOneSurface,
    agentOneBorder = AgentOneBorder,
    agentOneText = AgentOneText,
    agentTwoAccent = AgentTwoAccent,
    agentTwoSurface = AgentTwoSurface,
    agentTwoBorder = AgentTwoBorder,
    agentTwoText = AgentTwoText,
    moderatorAccent = ModeratorAccent,
    moderatorSurface = ModeratorSurface,
    moderatorBorder = ModeratorBorder,
    crimsonAccent = CrimsonAccent,
    crimsonAction = CrimsonAction,
    crimsonSurface = CrimsonSurface,
    crimsonBorder = CrimsonBorder
)

val LocalArenaColors = staticCompositionLocalOf { DarkArenaColors }

private val DebateDarkColorScheme = darkColorScheme(
    primary = IndigoAccent,
    onPrimary = ObsidianDeep,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = InkPrimary,
    secondary = AgentOneAccent,
    onSecondary = ObsidianDeep,
    secondaryContainer = AgentOneSurface,
    onSecondaryContainer = AgentOneText,
    tertiary = AgentTwoAccent,
    onTertiary = ObsidianDeep,
    tertiaryContainer = AgentTwoSurface,
    onTertiaryContainer = AgentTwoText,
    background = ObsidianCanvas,
    onBackground = InkPrimary,
    surface = ObsidianSurface,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = InkSecondary,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSubtle,
    error = CrimsonAccent,
    onError = ObsidianDeep,
    errorContainer = CrimsonSurface,
    onErrorContainer = CrimsonAccent
)

@Composable
fun DebateArenaTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalArenaColors provides DarkArenaColors) {
        MaterialTheme(
            colorScheme = DebateDarkColorScheme,
            typography = DebateTypography,
            content = content
        )
    }
}
