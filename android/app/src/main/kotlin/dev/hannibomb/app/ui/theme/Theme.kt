package dev.hannibomb.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import dev.hannibomb.app.data.DarkThemeMode
import dev.hannibomb.app.data.ThemePrefs

@Composable
fun HannibombTheme(
    prefs: ThemePrefs? = null,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val currentPrefs = prefs ?: ThemePrefs()
    val isDark =
        when (currentPrefs.darkThemeMode) {
            DarkThemeMode.FOLLOW_SYSTEM -> darkTheme
            DarkThemeMode.LIGHT -> false
            DarkThemeMode.DARK -> true
        }

    // Keep the application palette consistently purple instead of inheriting
    // the device's wallpaper colors (including on upgrades with old prefs).
    val baseScheme: ColorScheme =
        remember(isDark) {
            if (isDark) defaultDarkColorScheme else defaultLightColorScheme
        }

    val colorScheme =
        remember(baseScheme, isDark, currentPrefs.isAmoled) {
            if (isDark) {
                val lifted =
                    baseScheme.copy(
                        surfaceContainerLowest = baseScheme.surfaceContainer,
                        surfaceContainerLow = baseScheme.surfaceContainerHigh,
                        surfaceContainer = baseScheme.surfaceContainerHighest,
                        surfaceContainerHigh = baseScheme.surfaceBright,
                    )
                if (currentPrefs.isAmoled) {
                    lifted.copy(
                        background = Color.Black,
                        surface = Color.Black,
                        surfaceContainerLowest = Color.Black,
                        surfaceContainerLow = Color(0xFF0E100F),
                        surfaceContainer = Color(0xFF161817),
                        surfaceContainerHigh = Color(0xFF202221),
                        surfaceContainerHighest = Color(0xFF2B2D2C),
                    )
                } else {
                    lifted
                }
            } else {
                baseScheme.copy(
                    surfaceContainer = baseScheme.surfaceContainerLowest,
                )
            }
        }

    val semanticColors = if (isDark) DarkSemanticColors else LightSemanticColors

    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalHannibombSemanticColors provides semanticColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HannibombTypography,
            shapes = Shapes,
            content = content,
        )
    }
}

private val defaultDarkColorScheme =
    darkColorScheme(
        primary = Color(0xFFD0BCFF),
        onPrimary = Color(0xFF381E72),
        primaryContainer = Color(0xFF4F378B),
        onPrimaryContainer = Color(0xFFEADDFF),
        secondary = Color(0xFFCCC2DC),
        onSecondary = Color(0xFF332D41),
        secondaryContainer = Color(0xFF4A4458),
        onSecondaryContainer = Color(0xFFE8DEF8),
        tertiary = Color(0xFFEFB8C8),
        onTertiary = Color(0xFF492532),
        tertiaryContainer = Color(0xFF633B48),
        onTertiaryContainer = Color(0xFFFFD8E4),
        background = Color(0xFF141218),
        onBackground = Color(0xFFE6E0E9),
        surface = Color(0xFF141218),
        onSurface = Color(0xFFE6E0E9),
        surfaceVariant = Color(0xFF49454F),
        onSurfaceVariant = Color(0xFFCAC4D0),
        surfaceContainerLowest = Color(0xFF0F0D13),
        surfaceContainerLow = Color(0xFF1D1A22),
        surfaceContainer = Color(0xFF211E26),
        surfaceContainerHigh = Color(0xFF2B2830),
        surfaceContainerHighest = Color(0xFF36333B),
    )

private val defaultLightColorScheme =
    lightColorScheme(
        primary = Color(0xFF6750A4),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFEADDFF),
        onPrimaryContainer = Color(0xFF21005D),
        secondary = Color(0xFF625B71),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE8DEF8),
        onSecondaryContainer = Color(0xFF1D192B),
        tertiary = Color(0xFF7D5260),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFD8E4),
        onTertiaryContainer = Color(0xFF31101D),
        background = Color(0xFFFFFBFE),
        onBackground = Color(0xFF1C1B1F),
        surface = Color(0xFFFFFBFE),
        onSurface = Color(0xFF1C1B1F),
        surfaceVariant = Color(0xFFE7E0EC),
        onSurfaceVariant = Color(0xFF49454F),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF7F2FA),
        surfaceContainer = Color(0xFFF3EDF7),
        surfaceContainerHigh = Color(0xFFECE6F0),
        surfaceContainerHighest = Color(0xFFE6E0E9),
    )

object HannibombTheme {
    val semantic: HannibombSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHannibombSemanticColors.current
}
