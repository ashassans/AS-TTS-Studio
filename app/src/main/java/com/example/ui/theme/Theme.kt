package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.model.ThemeMode

@Immutable
data class VoxMakerExtendedColors(
    val borderSubtle: Color,
    val surfaceElevated: Color,
    val accentGradientStart: Color,
    val accentGradientEnd: Color,
    val aiAccent: Color,
    val aiContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val isDark: Boolean
)

val LocalVoxMakerColors = staticCompositionLocalOf {
    VoxMakerExtendedColors(
        borderSubtle = DaylightBorder,
        surfaceElevated = DaylightSurfaceElevated,
        accentGradientStart = InkPrimaryLight,
        accentGradientEnd = Color(0xFF27272A),
        aiAccent = VioletAiAccent,
        aiContainer = VioletAiSoftBg,
        success = StatusEmerald,
        successContainer = StatusEmeraldBg,
        warning = StatusAmber,
        warningContainer = StatusAmberBg,
        danger = StatusRose,
        dangerContainer = StatusRoseBg,
        isDark = false
    )
}

private val StudioLightColorScheme = lightColorScheme(
    primary = InkPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = DaylightSurfaceElevated,
    onPrimaryContainer = InkPrimaryLight,
    secondary = VioletAiAccent,
    onSecondary = Color.White,
    secondaryContainer = VioletAiSoftBg,
    onSecondaryContainer = Color(0xFF3B0764),
    tertiary = InkSecondaryLight,
    onTertiary = Color.White,
    background = DaylightBackground,
    onBackground = InkPrimaryLight,
    surface = DaylightSurface,
    onSurface = InkPrimaryLight,
    surfaceVariant = DaylightSurfaceElevated,
    onSurfaceVariant = InkSecondaryLight,
    outline = DaylightBorder,
    outlineVariant = Color(0xFFF0F1F5),
    error = StatusRose,
    onError = Color.White,
    errorContainer = StatusRoseBg,
    onErrorContainer = Color(0xFF881337)
)

private val StudioDarkColorScheme = darkColorScheme(
    primary = InkPrimaryDark,
    onPrimary = ObsidianBackground,
    primaryContainer = ObsidianSurfaceHighest,
    onPrimaryContainer = InkPrimaryDark,
    secondary = VioletAiDark,
    onSecondary = Color(0xFF1A1033),
    secondaryContainer = VioletAiDarkBg,
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = InkSecondaryDark,
    onTertiary = ObsidianBackground,
    background = ObsidianBackground,
    onBackground = InkPrimaryDark,
    surface = ObsidianSurface,
    onSurface = InkPrimaryDark,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = InkSecondaryDark,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF232634),
    error = Color(0xFFF43F5E),
    onError = Color.White,
    errorContainer = StatusRoseBgDark,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VoxMakerTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    val extendedColors = if (darkTheme) {
        VoxMakerExtendedColors(
            borderSubtle = ObsidianBorder,
            surfaceElevated = ObsidianSurfaceElevated,
            accentGradientStart = Color(0xFFF4F4F5),
            accentGradientEnd = Color(0xFFD4D4D8),
            aiAccent = VioletAiDark,
            aiContainer = VioletAiDarkBg.copy(alpha = 0.6f),
            success = Color(0xFF10B981),
            successContainer = StatusEmeraldBgDark.copy(alpha = 0.45f),
            warning = Color(0xFFF59E0B),
            warningContainer = StatusAmberBgDark.copy(alpha = 0.45f),
            danger = Color(0xFFF43F5E),
            dangerContainer = StatusRoseBgDark.copy(alpha = 0.45f),
            isDark = true
        )
    } else {
        VoxMakerExtendedColors(
            borderSubtle = DaylightBorder,
            surfaceElevated = DaylightSurfaceElevated,
            accentGradientStart = InkPrimaryLight,
            accentGradientEnd = Color(0xFF27272A),
            aiAccent = VioletAiAccent,
            aiContainer = VioletAiSoftBg,
            success = StatusEmerald,
            successContainer = StatusEmeraldBg,
            warning = StatusAmber,
            warningContainer = StatusAmberBg,
            danger = StatusRose,
            dangerContainer = StatusRoseBg,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalVoxMakerColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VoxMakerTypography,
            shapes = StudioShapes,
            content = content
        )
    }
}
