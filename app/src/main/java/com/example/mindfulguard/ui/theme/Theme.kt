package com.example.mindfulguard.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import com.example.mindfulguard.data.PopupFont

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F6B48),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB4F1C7),
    onPrimaryContainer = Color(0xFF092112),
    secondaryContainer = Color(0xFFD5E8D8),
    onSecondaryContainer = Color(0xFF111F16),
    background = Color(0xFFF6FAF6),
    surface = Color(0xFFF6FAF6),
    surfaceContainer = Color(0xFFEAEFE9),
    surfaceContainerHigh = Color(0xFFE4EAE3),
    onSurface = Color(0xFF181D19),
    onSurfaceVariant = Color(0xFF414942),
    outlineVariant = Color(0xFFC1C9BF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF99D4AC),
    onPrimary = Color(0xFF00391D),
    primaryContainer = Color(0xFF145232),
    onPrimaryContainer = Color(0xFFB4F1C7),
    secondaryContainer = Color(0xFF394B3E),
    onSecondaryContainer = Color(0xFFD5E8D8),
    background = Color(0xFF101511),
    surface = Color(0xFF101511),
    surfaceContainer = Color(0xFF1C211D),
    surfaceContainerHigh = Color(0xFF272C27),
    onSurface = Color(0xFFE0E4DF),
    onSurfaceVariant = Color(0xFFC1C9BF),
    outlineVariant = Color(0xFF414942)
)

@Composable
fun MindfulGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (darkTheme) DarkColors else LightColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(colorScheme = colorScheme, content = content)
}

fun PopupFont.toFontFamily(): FontFamily = when (this) {
    PopupFont.SYSTEM_DEFAULT -> FontFamily.Default
    PopupFont.GEOMETRIC_SANS -> FontFamily.SansSerif
    PopupFont.EDITORIAL_SERIF -> FontFamily.Serif
    PopupFont.MONOSPACE -> FontFamily.Monospace
}
