package com.example.mindfulguard.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

@Immutable
data class InstalledApp(
    val name: String,
    val packageName: String,
    val isMonitored: Boolean,
    val icon: ImageBitmap? = null
)

@Immutable
data class ProductivityShortcuts(
    val calendarEnabled: Boolean = true,
    val selectedCalendarPackage: String = "",
    val remindersEnabled: Boolean = true,
    val selectedReminderPackage: String = "",
    val priorityNoteEnabled: Boolean = true,
    val priorityNoteUri: String? = null,
    val priorityNoteName: String? = null
)

@Immutable
data class ThemeConfig(
    val background: PopupBackground = PopupBackground.MATERIAL_YOU,
    val customWallpaperUri: String? = null,
    val font: PopupFont = PopupFont.GEOMETRIC_SANS,
    val card: PopupCardStyle = PopupCardStyle.ELEVATED_PILL,
    val animation: PopupEntrance = PopupEntrance.GENTLE_FADE_SCALE
)

enum class PopupBackground(val label: String) {
    MATERIAL_YOU("Material You"),
    OLED_BLACK("OLED Black"),
    FROSTED_BLUR("Frosted Blur"),
    CUSTOM_GALLERY("Gallery Wallpaper")
}

enum class PopupFont(val label: String) {
    SYSTEM_DEFAULT("System Default"),
    GEOMETRIC_SANS("Geometric Sans"),
    EDITORIAL_SERIF("Editorial Serif"),
    MONOSPACE("Monospace")
}

enum class PopupCardStyle(val label: String) {
    MINIMAL_FLAT("Minimal Flat"),
    ELEVATED_PILL("Elevated Pill"),
    OUTLINED_GLASS("Outlined Glass")
}

enum class PopupEntrance(val label: String) {
    GENTLE_FADE_SCALE("Fade & Scale"),
    CALM_BREATHING_PULSE("Breathing Pulse"),
    SLIDE_UP("Slide Up")
}
