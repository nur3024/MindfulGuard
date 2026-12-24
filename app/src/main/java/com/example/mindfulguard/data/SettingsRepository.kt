package com.example.mindfulguard.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap

private val Context.settingsDataStore by preferencesDataStore(name = "mindful_guard_settings")

data class SettingsSnapshot(
    val monitoredPackages: Set<String> = emptySet(),
    val cooldowns: Map<String, Long> = emptyMap(),
    val shortcuts: ProductivityShortcuts = ProductivityShortcuts(),
    val theme: ThemeConfig = ThemeConfig()
)

class SettingsRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _settings = MutableStateFlow(SettingsSnapshot())
    private val sessionMinutes = ConcurrentHashMap<String, Int>()
    private val initialLoad = CompletableDeferred<Unit>()

    val settings: StateFlow<SettingsSnapshot> = _settings.asStateFlow()

    init {
        scope.launch {
            load()
        }
    }

    fun getSnapshot(): SettingsSnapshot {
        if (!initialLoad.isCompleted) {
            runBlocking {
                initialLoad.await()
            }
        }
        return _settings.value
    }

    private suspend fun load() {
        try {
            val preferences = context.settingsDataStore.data.first()
            _settings.value = snapshotFromPreferences(preferences)
        } finally {
            initialLoad.complete(Unit)
        }
    }

    private fun snapshotFromPreferences(preferences: Preferences): SettingsSnapshot {
        val now = System.currentTimeMillis()
        return SettingsSnapshot(
            monitoredPackages = preferences[MONITORED_PACKAGES] ?: emptySet(),
            cooldowns = parseCooldowns(preferences[COOLDOWN_MAP] ?: "").filterValues { it > now },
            shortcuts = ProductivityShortcuts(
                calendarEnabled = preferences[CALENDAR_ENABLED] ?: true,
                selectedCalendarPackage = preferences[CALENDAR_PACKAGE] ?: "",
                remindersEnabled = preferences[REMINDERS_ENABLED] ?: true,
                selectedReminderPackage = preferences[REMINDERS_PACKAGE] ?: "",
                priorityNoteEnabled = preferences[PRIORITY_NOTE_ENABLED] ?: true,
                priorityNoteUri = preferences[PRIORITY_NOTE_URI]?.takeIf { it.isNotBlank() },
                priorityNoteName = preferences[PRIORITY_NOTE_NAME]?.takeIf { it.isNotBlank() }
            ),
            theme = ThemeConfig(
                background = enumValueOrDefault(preferences[THEME_BACKGROUND], PopupBackground.MATERIAL_YOU),
                customWallpaperUri = preferences[CUSTOM_WALLPAPER_URI]?.takeIf { it.isNotBlank() },
                font = enumValueOrDefault(preferences[THEME_FONT], PopupFont.GEOMETRIC_SANS),
                card = enumValueOrDefault(preferences[THEME_CARD], PopupCardStyle.ELEVATED_PILL),
                animation = enumValueOrDefault(preferences[THEME_ANIMATION], PopupEntrance.GENTLE_FADE_SCALE)
            )
        )
    }

    fun setMonitored(packageName: String, monitored: Boolean) {
        _settings.update { current ->
            val updated = if (monitored) {
                current.monitoredPackages + packageName
            } else {
                current.monitoredPackages - packageName
            }
            current.copy(monitoredPackages = updated)
        }
        scope.launch {
            initialLoad.await()
            context.settingsDataStore.edit { preferences ->
                val current = preferences[MONITORED_PACKAGES].orEmpty()
                preferences[MONITORED_PACKAGES] = if (monitored) {
                    current + packageName
                } else {
                    current - packageName
                }
            }
        }
    }

    fun startSession(packageName: String, minutes: Int) {
        sessionMinutes[packageName] = minutes
        setCooldown(packageName, System.currentTimeMillis() + minutes * 60_000L)
    }

    /** Length of the latest session, or 0 if unknown (for example after a process restart). */
    fun lastSessionMinutes(packageName: String): Int = sessionMinutes[packageName] ?: 0

    private fun setCooldown(packageName: String, expiry: Long) {
        val now = System.currentTimeMillis()
        _settings.update { current ->
            val updated = (current.cooldowns + (packageName to expiry))
                .filterValues { it > now }
            current.copy(cooldowns = updated)
        }
        scope.launch {
            initialLoad.await()
            context.settingsDataStore.edit { preferences ->
                val current = parseCooldowns(preferences[COOLDOWN_MAP] ?: "")
                preferences[COOLDOWN_MAP] = (current + (packageName to expiry))
                    .filterValues { it > System.currentTimeMillis() }
                    .map { (key, value) -> "$key=$value" }
                    .joinToString(",")
            }
        }
    }

    fun updateShortcuts(shortcuts: ProductivityShortcuts) {
        _settings.update { it.copy(shortcuts = shortcuts) }
        scope.launch {
            initialLoad.await()
            context.settingsDataStore.edit { preferences ->
                preferences[CALENDAR_ENABLED] = shortcuts.calendarEnabled
                preferences[CALENDAR_PACKAGE] = shortcuts.selectedCalendarPackage
                preferences[REMINDERS_ENABLED] = shortcuts.remindersEnabled
                preferences[REMINDERS_PACKAGE] = shortcuts.selectedReminderPackage
                preferences[PRIORITY_NOTE_ENABLED] = shortcuts.priorityNoteEnabled
                val noteUri = shortcuts.priorityNoteUri?.takeIf { it.isNotBlank() }
                if (noteUri != null) preferences[PRIORITY_NOTE_URI] = noteUri else preferences.remove(PRIORITY_NOTE_URI)
                val noteName = shortcuts.priorityNoteName?.takeIf { it.isNotBlank() }
                if (noteName != null) preferences[PRIORITY_NOTE_NAME] = noteName else preferences.remove(PRIORITY_NOTE_NAME)
            }
        }
    }

    fun updateTheme(theme: ThemeConfig) {
        _settings.update { it.copy(theme = theme) }
        scope.launch {
            initialLoad.await()
            context.settingsDataStore.edit { preferences ->
                preferences[THEME_BACKGROUND] = theme.background.name
                val wallpaperUri = theme.customWallpaperUri?.takeIf { it.isNotBlank() }
                if (wallpaperUri != null) preferences[CUSTOM_WALLPAPER_URI] = wallpaperUri else preferences.remove(CUSTOM_WALLPAPER_URI)
                preferences[THEME_FONT] = theme.font.name
                preferences[THEME_CARD] = theme.card.name
                preferences[THEME_ANIMATION] = theme.animation.name
            }
        }
    }

    fun observe(): Flow<SettingsSnapshot> = settings

    private fun parseCooldowns(value: String): Map<String, Long> {
        if (value.isBlank()) return emptyMap()
        return value.split(",")
            .mapNotNull { entry ->
                val parts = entry.split("=", limit = 2)
                if (parts.size != 2) null else parts[1].toLongOrNull()?.let { parts[0] to it }
            }
            .toMap()
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String?, default: T): T {
        return enumValues<T>().firstOrNull { it.name == value } ?: default
    }

    private companion object {
        val MONITORED_PACKAGES = stringSetPreferencesKey("monitored_packages")
        val COOLDOWN_MAP = stringPreferencesKey("cooldown_map")
        val CALENDAR_ENABLED = booleanPreferencesKey("calendar_enabled")
        val CALENDAR_PACKAGE = stringPreferencesKey("calendar_package")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDERS_PACKAGE = stringPreferencesKey("reminders_package")
        val PRIORITY_NOTE_ENABLED = booleanPreferencesKey("priority_note_enabled")
        val PRIORITY_NOTE_URI = stringPreferencesKey("priority_note_uri")
        val PRIORITY_NOTE_NAME = stringPreferencesKey("priority_note_name")
        val THEME_BACKGROUND = stringPreferencesKey("theme_background")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val THEME_FONT = stringPreferencesKey("theme_font")
        val THEME_CARD = stringPreferencesKey("theme_card")
        val THEME_ANIMATION = stringPreferencesKey("theme_animation")
    }
}
