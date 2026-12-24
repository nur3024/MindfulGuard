package com.example.mindfulguard.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.mindfulguard.data.PopupBackground
import com.example.mindfulguard.data.PopupCardStyle
import com.example.mindfulguard.data.PopupEntrance
import com.example.mindfulguard.data.PopupFont
import com.example.mindfulguard.data.ThemeConfig
import com.example.mindfulguard.ui.components.ThemeBackdropBox
import com.example.mindfulguard.ui.components.cardBorder
import com.example.mindfulguard.ui.components.cardContainerColor
import com.example.mindfulguard.ui.components.cardShape
import com.example.mindfulguard.ui.theme.toFontFamily

@Composable
fun ThemeScreen(
    theme: ThemeConfig,
    priorityNote: String,
    onThemeChange: (ThemeConfig) -> Unit,
    onPickWallpaper: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        LivePreview(theme = theme, priorityNote = priorityNote)

        OptionGroup("Background") {
            PopupBackground.entries.forEach { option ->
                FilterChip(
                    selected = theme.background == option,
                    onClick = {
                        if (option == PopupBackground.CUSTOM_GALLERY && theme.customWallpaperUri.isNullOrBlank()) {
                            onPickWallpaper()
                        }
                        onThemeChange(theme.copy(background = option))
                    },
                    label = { Text(option.label) }
                )
            }
        }

        if (theme.background == PopupBackground.CUSTOM_GALLERY) {
            OutlinedButton(onClick = onPickWallpaper, modifier = Modifier.fillMaxWidth()) {
                Text(if (theme.customWallpaperUri.isNullOrBlank()) "Choose custom wallpaper" else "Change custom wallpaper")
            }
        }

        OptionGroup("Font") {
            PopupFont.entries.forEach { option ->
                FilterChip(
                    selected = theme.font == option,
                    onClick = { onThemeChange(theme.copy(font = option)) },
                    label = { Text(option.label) }
                )
            }
        }

        OptionGroup("Card style") {
            PopupCardStyle.entries.forEach { option ->
                FilterChip(
                    selected = theme.card == option,
                    onClick = { onThemeChange(theme.copy(card = option)) },
                    label = { Text(option.label) }
                )
            }
        }

        OptionGroup("Entrance animation") {
            PopupEntrance.entries.forEach { option ->
                FilterChip(
                    selected = theme.animation == option,
                    onClick = { onThemeChange(theme.copy(animation = option)) },
                    label = { Text(option.label) }
                )
            }
        }
    }
}

@Composable
private fun OptionGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun LivePreview(theme: ThemeConfig, priorityNote: String) {
    val isDark = theme.background == PopupBackground.OLED_BLACK || theme.background == PopupBackground.CUSTOM_GALLERY
    val textColor = if (isDark) Color(0xFFF3F4F3) else MaterialTheme.colorScheme.onSurface
    val secondaryColor = if (isDark) Color(0xFFB4BBB6) else MaterialTheme.colorScheme.onSurfaceVariant

    ThemeBackdropBox(
        theme = theme,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .padding(0.dp)
    ) {
        Surface(
            shape = theme.cardShape(),
            color = theme.cardContainerColor(isDark),
            border = theme.cardBorder(isDark),
            tonalElevation = if (theme.card == PopupCardStyle.ELEVATED_PILL) 8.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (priorityNote.isNotBlank()) {
                    Text(
                        "Priority: $priorityNote",
                        fontFamily = theme.font.toFontFamily(),
                        style = MaterialTheme.typography.labelMedium,
                        color = textColor.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                }
                Text(
                    "IS THAT REALLY WHAT YOU HAVE TAKEN YOUR PHONE FOR?",
                    fontFamily = theme.font.toFontFamily(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    textAlign = TextAlign.Center
                )
                Text("No, take me back", color = secondaryColor)
            }
        }
    }
}
