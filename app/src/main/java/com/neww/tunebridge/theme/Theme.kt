package com.neww.tunebridge.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.neww.tunebridge.core.db.SettingsRepository

@Immutable
data class AudioraTokens(
    val background: Color,
    val surface: Color,
    val ambientGlowPrimary: Color,
    val ambientGlowSoft: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val dockSurface: Color,
    val miniPlayerSurface: Color,
    val playerControlSurface: Color,
    val playerTopButtonSurface: Color
)

private val OliveNeonTokens = AudioraTokens(
    background = OliveBackground,
    surface = OliveSurface,
    ambientGlowPrimary = OliveAmbientGlow,
    ambientGlowSoft = OliveAmbientSoft,
    glassSurface = OliveGlassSurface,
    glassBorder = GlassBorderLight,
    dockSurface = OliveDockSurface,
    miniPlayerSurface = OliveMiniPlayerSurface,
    playerControlSurface = OliveControlSurface,
    playerTopButtonSurface = OliveTopButtonSurface
)

private val ClassicBwTokens = AudioraTokens(
    background = BwBackground,
    surface = BwSurface,
    ambientGlowPrimary = BwAmbientGlow,
    ambientGlowSoft = BwAmbientSoft,
    glassSurface = BwGlassSurface,
    glassBorder = GlassBorderLight,
    dockSurface = BwDockSurface,
    miniPlayerSurface = BwMiniPlayerSurface,
    playerControlSurface = BwControlSurface,
    playerTopButtonSurface = BwTopButtonSurface
)

val LocalAudioraTokens = staticCompositionLocalOf { OliveNeonTokens }

object AudioraTheme {
    val tokens: AudioraTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalAudioraTokens.current
}

private val OliveNeonColorScheme = darkColorScheme(
    primary = OlivePrimary,
    onPrimary = OliveOnPrimary,
    secondary = OliveSecondary,
    onSecondary = OliveOnPrimary,
    background = OliveBackground,
    surface = OliveSurface,
    surfaceVariant = OliveSurfaceVariant,
    onBackground = OliveOnBackground,
    onSurface = OliveOnSurface,
    onSurfaceVariant = OliveOnSurfaceVariant
)

private val ClassicBwColorScheme = darkColorScheme(
    primary = BwPrimary,
    onPrimary = BwOnPrimary,
    secondary = BwSecondary,
    onSecondary = BwOnPrimary,
    background = BwBackground,
    surface = BwSurface,
    surfaceVariant = BwSurfaceVariant,
    onBackground = BwOnBackground,
    onSurface = BwOnSurface,
    onSurfaceVariant = BwOnSurfaceVariant
)

@Composable
fun TuneBridgeTheme(
    themeName: String = SettingsRepository.THEME_OLIVE_NEON,
    content: @Composable () -> Unit
) {
    val isClassicBw = themeName == SettingsRepository.THEME_CLASSIC_BW
    val colorScheme = if (isClassicBw) ClassicBwColorScheme else OliveNeonColorScheme
    val tokens = if (isClassicBw) ClassicBwTokens else OliveNeonTokens

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(colorScheme.background) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
        }
    }

    CompositionLocalProvider(LocalAudioraTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
