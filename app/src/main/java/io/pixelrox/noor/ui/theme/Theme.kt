package io.pixelrox.noor.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.pixelrox.noor.data.AppSettings

/**
 * Noor theme: user palette (5 choices) x theme mode (light / dark / auto) x
 * font-size scale (4 steps). Gold is the shared accent in every palette,
 * matching the web app.
 */
@Composable
fun NoorTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (settings.themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme() // "auto"
    }
    val palette = paletteById(settings.paletteId)
    val scale = NoorFontSize.fromId(settings.fontSizeId).scale

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.primaryDark,
            onPrimary = Color.White,
            secondary = palette.secondaryDark,
            onSecondary = Color.Black,
            tertiary = NoorGold,
            background = Color(0xFF121212),
            surface = Color(0xFF1E1E1E),
            surfaceVariant = palette.containerDark,
            onBackground = Color(0xFFF5F5F0),
            onSurface = Color(0xFFF5F5F0),
            error = Color(0xFFCF6679),
        )
    } else {
        lightColorScheme(
            primary = palette.primaryLight,
            onPrimary = Color.White,
            secondary = palette.secondaryLight,
            onSecondary = Color.Black,
            tertiary = NoorGold,
            background = NoorSand,
            surface = Color.White,
            surfaceVariant = palette.containerLight,
            onBackground = Color(0xFF1C1B1F),
            onSurface = Color(0xFF1C1B1F),
            error = Color(0xFFB3261E),
        )
    }

    // Scale every text style by the user's font-size choice.
    val scaledTypography = NoorTypography.copy(
        displayLarge = NoorTypography.displayLarge.copy(fontSize = NoorTypography.displayLarge.fontSize * scale),
        headlineLarge = NoorTypography.headlineLarge.copy(fontSize = NoorTypography.headlineLarge.fontSize * scale),
        headlineMedium = NoorTypography.headlineMedium.copy(fontSize = NoorTypography.headlineMedium.fontSize * scale),
        titleLarge = NoorTypography.titleLarge.copy(fontSize = NoorTypography.titleLarge.fontSize * scale),
        titleMedium = NoorTypography.titleMedium.copy(fontSize = NoorTypography.titleMedium.fontSize * scale),
        bodyLarge = NoorTypography.bodyLarge.copy(fontSize = NoorTypography.bodyLarge.fontSize * scale),
        bodyMedium = NoorTypography.bodyMedium.copy(fontSize = NoorTypography.bodyMedium.fontSize * scale),
        bodySmall = NoorTypography.bodySmall.copy(fontSize = NoorTypography.bodySmall.fontSize * scale),
        labelLarge = NoorTypography.labelLarge.copy(fontSize = NoorTypography.labelLarge.fontSize * scale),
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = scaledTypography,
        content = content,
    )
}
