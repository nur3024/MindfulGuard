package com.example.mindfulguard

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.mindfulguard.data.AppListModel
import com.example.mindfulguard.data.InstalledApp
import com.example.mindfulguard.data.LaunchableApp
import com.example.mindfulguard.data.ProductivityShortcuts
import com.example.mindfulguard.data.ThemeConfig
import com.example.mindfulguard.service.AppGuardAccessibilityService
import com.example.mindfulguard.ui.screens.SettingsScreen
import com.example.mindfulguard.ui.screens.ThemeScreen
import com.example.mindfulguard.ui.theme.MindfulGuardTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Screen {
    SETTINGS,
    THEME
}

private fun queryFileName(context: Context, uri: Uri): String {
    return (context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
    } ?: uri.lastPathSegment?.substringAfterLast('/')) ?: "Attached Note"
}

private data class AppPickerRequest(
    val title: String,
    val apps: List<LaunchableApp>,
    val onPick: (String) -> Unit
)

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        ViewModelProvider.AndroidViewModelFactory.getInstance(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MindfulGuardTheme {
                MainRoute(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshGuardStatus()
    }
}

class MainViewModel(application: android.app.Application) : AndroidViewModel(application) {
    private val repository = (application as MindfulGuardApplication).settingsRepository
    val settings = repository.settings

    private val _apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val apps: StateFlow<List<InstalledApp>> = _apps.asStateFlow()

    private val _isGuardEnabled = MutableStateFlow(false)
    val isGuardEnabled: StateFlow<Boolean> = _isGuardEnabled.asStateFlow()

    init {
        refreshGuardStatus()
        viewModelScope.launch {
            val context = getApplication<MindfulGuardApplication>()
            val launchableApps = withContext(Dispatchers.IO) {
                AppListModel.loadLaunchableApps(context)
                    .filter { it.packageName != context.packageName && it.packageName !in IGNORED_APP_PACKAGES }
                    .distinctBy { it.packageName }
            }
            val monitored = withContext(Dispatchers.IO) {
                repository.getSnapshot().monitoredPackages
            }
            _apps.value = withContext(Dispatchers.IO) {
                launchableApps.map { app ->
                    val iconBitmap = runCatching { app.icon.toBitmap(96, 96).asImageBitmap() }.getOrNull()
                    InstalledApp(
                        name = app.name,
                        packageName = app.packageName,
                        isMonitored = app.packageName in monitored,
                        icon = iconBitmap
                    )
                }
            }
        }
    }

    fun refreshGuardStatus() {
        _isGuardEnabled.value = isAccessibilityServiceEnabled(getApplication())
    }

    fun openAccessibilitySettings() {
        getApplication<MindfulGuardApplication>().startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun setMonitored(packageName: String, monitored: Boolean) {
        repository.setMonitored(packageName, monitored)
        _apps.value = _apps.value.map {
            if (it.packageName == packageName) it.copy(isMonitored = monitored) else it
        }
    }

    fun updateShortcuts(shortcuts: ProductivityShortcuts) = repository.updateShortcuts(shortcuts)

    fun updateTheme(theme: ThemeConfig) = repository.updateTheme(theme)

    fun persistUri(uri: Uri) {
        runCatching {
            getApplication<MindfulGuardApplication>().contentResolver
                .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun loadLaunchableApps(context: Context): List<LaunchableApp> {
        return withContext(Dispatchers.IO) {
            AppListModel.loadLaunchableApps(context)
                .filter { it.packageName != context.packageName && it.packageName !in IGNORED_APP_PACKAGES }
                .distinctBy { it.packageName }
                .sortedBy { it.name.lowercase() }
        }
    }

    private fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val targetComponent = ComponentName(context, AppGuardAccessibilityService::class.java)
        val accessibilityManager = context.getSystemService(AccessibilityManager::class.java)
        val enabledList = accessibilityManager
            ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .orEmpty()
        if (enabledList.any {
                val info = it.resolveInfo?.serviceInfo
                info != null && info.packageName == context.packageName && info.name == targetComponent.className
            }
        ) {
            return true
        }

        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabledServices.split(':').any { entry ->
            ComponentName.unflattenFromString(entry) == targetComponent ||
                entry.equals(targetComponent.flattenToShortString(), ignoreCase = true) ||
                entry.equals(targetComponent.flattenToString(), ignoreCase = true)
        }
    }

    private companion object {
        val IGNORED_APP_PACKAGES = setOf("com.android.systemui")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainRoute(viewModel: MainViewModel) {
    var screen by remember { mutableStateOf(Screen.SETTINGS) }
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val guardEnabled by viewModel.isGuardEnabled.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var appPicker by remember { mutableStateOf<AppPickerRequest?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val notePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.persistUri(uri)
            viewModel.updateShortcuts(
                settings.shortcuts.copy(
                    priorityNoteUri = uri.toString(),
                    priorityNoteName = queryFileName(context, uri)
                )
            )
        }
    }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.persistUri(uri)
            viewModel.updateTheme(settings.theme.copy(customWallpaperUri = uri.toString()))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (screen == Screen.THEME) {
                        IconButton(onClick = { screen = Screen.SETTINGS }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                title = {
                    Column {
                        Text("MindfulGuard", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${apps.count { it.isMonitored }} apps protected",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (screen == Screen.SETTINGS) {
                        IconButton(
                            onClick = {
                                val previewPkg = apps.firstOrNull { it.isMonitored }?.packageName
                                    ?: apps.firstOrNull()?.packageName
                                    ?: ""
                                context.startActivity(
                                    Intent(context, InterceptionActivity::class.java)
                                        .putExtra(InterceptionActivity.EXTRA_PACKAGE_NAME, previewPkg)
                                        .putExtra(InterceptionActivity.EXTRA_IS_PREVIEW, true)
                                )
                            }
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = "Preview pause popup")
                        }
                        FilledTonalButton(
                            onClick = { screen = Screen.THEME },
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Icon(Icons.Outlined.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Theme")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (screen == Screen.SETTINGS) {
            SettingsScreen(
                guardEnabled = guardEnabled,
                apps = apps,
                shortcuts = settings.shortcuts,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onGuardAction = viewModel::openAccessibilitySettings,
                onToggleApp = viewModel::setMonitored,
                onShortcutsChange = viewModel::updateShortcuts,
                onPickNote = { notePicker.launch(arrayOf("application/pdf", "text/plain", "text/markdown")) },
                onClearNote = {
                    viewModel.updateShortcuts(
                        settings.shortcuts.copy(priorityNoteUri = null, priorityNoteName = null)
                    )
                },
                onPickCalendar = {
                    coroutineScope.launch {
                        appPicker = AppPickerRequest("Choose Calendar", viewModel.loadLaunchableApps(context)) { packageName ->
                            viewModel.updateShortcuts(settings.shortcuts.copy(selectedCalendarPackage = packageName))
                        }
                    }
                },
                onPickReminders = {
                    coroutineScope.launch {
                        appPicker = AppPickerRequest("Choose Reminders", viewModel.loadLaunchableApps(context)) { packageName ->
                            viewModel.updateShortcuts(settings.shortcuts.copy(selectedReminderPackage = packageName))
                        }
                    }
                },
                modifier = Modifier.padding(padding)
            )
        } else {
            ThemeScreen(
                theme = settings.theme,
                priorityNote = settings.shortcuts.priorityNoteName.orEmpty(),
                onThemeChange = viewModel::updateTheme,
                onPickWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) },
                modifier = Modifier.padding(padding)
            )
        }

        appPicker?.let { request ->
            AppPickerDialog(
                request = request,
                onDismiss = { appPicker = null }
            )
        }
    }
}

@Composable
private fun AppPickerDialog(
    request: AppPickerRequest,
    onDismiss: () -> Unit
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item {
                    Text(
                        request.title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(20.dp)
                    )
                }
                items(request.apps.size) { index ->
                    val app = request.apps[index]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                request.onPick(app.packageName)
                                onDismiss()
                            }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val iconPainter = remember(app.packageName) {
                            BitmapPainter(app.icon.toBitmap(48, 48).asImageBitmap())
                        }
                        Image(
                            painter = iconPainter,
                            contentDescription = null,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(app.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
