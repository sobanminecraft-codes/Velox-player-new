package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode { DARK, SYSTEM, LIGHT }

private val VeloxDarkColorScheme = darkColorScheme(
    primary = AmberCoral,
    onPrimary = Color.White,
    primaryContainer = AmberCoralContainer,
    onPrimaryContainer = AmberCoralOnContainer,
    secondary = GlacierCyan,
    onSecondary = Color(0xFF041C2B),
    secondaryContainer = GlacierCyanContainer,
    onSecondaryContainer = GlacierCyanOnContainer,
    tertiary = WarmGold,
    onTertiary = Color(0xFF281600),
    tertiaryContainer = WarmGoldContainer,
    onTertiaryContainer = Color(0xFFFFE5C2),
    background = ObsidianBase,
    onBackground = WarmIvory,
    surface = ObsidianSurface,
    onSurface = WarmIvory,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = CoolMutedText,
    surfaceContainerLowest = ObsidianBase,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF2C3245),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = CinemaDanger,
    onError = Color.White,
    errorContainer = CinemaDangerContainer,
    onErrorContainer = Color(0xFFFFCBD0),
)

private val VeloxLightColorScheme = lightColorScheme(
    primary = AmberDeep,
    onPrimary = Color.White,
    primaryContainer = AmberLightContainer,
    onPrimaryContainer = Color(0xFF451303),
    secondary = CyanDeep,
    onSecondary = Color.White,
    secondaryContainer = CyanLightContainer,
    onSecondaryContainer = Color(0xFF062C42),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightMutedInk,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightCanvas,
    surfaceContainer = LightSurfaceHigh,
    surfaceContainerHigh = LightSurfaceHighest,
    surfaceContainerHighest = Color(0xFFDDD7CE),
    outline = LightOutline,
    outlineVariant = Color(0xFFE5DFD7),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF5A0A0A),
)

val VeloxShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VeloxPlayerTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    forceDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val useDark = when {
        forceDark -> true
        themeMode == ThemeMode.DARK -> true
        themeMode == ThemeMode.LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) VeloxDarkColorScheme else VeloxLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDark
            insetsController.isAppearanceLightNavigationBars = !useDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VeloxTypography,
        shapes = VeloxShapes,
        content = content,
    )
}
