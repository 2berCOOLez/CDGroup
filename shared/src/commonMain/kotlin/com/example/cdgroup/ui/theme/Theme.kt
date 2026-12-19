package com.example.cdgroup.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.example.cdgroup.platform.dynamicColorScheme

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun CDGroupTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = if (dynamicColor) dynamicColorScheme(darkTheme) else null
    val colorScheme = colors ?: if (darkTheme) DarkColorScheme else LightColorScheme

    val appColors = if (darkTheme) DarkAppColors else LightAppColors
    val themedScheme = colorScheme.copy(
        primary = appColors.accentBlue,
        background = appColors.backgroundBase,
        surface = appColors.dialogSurface,
        onBackground = appColors.primaryText,
        onSurface = appColors.primaryText,
        onSurfaceVariant = appColors.secondaryText,
        outline = appColors.cardBorder
    )
    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = themedScheme,
            typography = Typography,
            content = content
        )
    }
}
