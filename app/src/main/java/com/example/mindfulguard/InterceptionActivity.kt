package com.example.mindfulguard

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mindfulguard.data.PopupBackground
import com.example.mindfulguard.data.PopupCardStyle
import com.example.mindfulguard.data.PopupEntrance
import com.example.mindfulguard.data.ProductivityShortcuts
import com.example.mindfulguard.data.ThemeConfig
import com.example.mindfulguard.ui.components.ThemeBackdropBox
import com.example.mindfulguard.ui.components.cardBorder
import com.example.mindfulguard.ui.components.cardContainerColor
import com.example.mindfulguard.ui.components.cardShape
import com.example.mindfulguard.ui.theme.MindfulGuardTheme
import com.example.mindfulguard.ui.theme.toFontFamily

class InterceptionActivity : ComponentActivity() {
    private val repository by lazy { (application as MindfulGuardApplication).settingsRepository }
    private var targetPackageState by mutableStateOf("")
    private var isPreviewState by mutableStateOf(false)
    private var intentEpoch by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readIntent(intent)
        setContent {
            MindfulGuardTheme {
                val settings by repository.settings.collectAsStateWithLifecycle()
                InterceptionRoute(
                    targetPackage = targetPackageState,
                    intentEpoch = intentEpoch,
                    theme = settings.theme,
                    shortcuts = settings.shortcuts,
                    onContinue = { minutes ->
                        if (!isPreviewState && targetPackageState.isNotBlank()) {
                            repository.setCooldown(
                                targetPackageState,
                                System.currentTimeMillis() + minutes * 60_000L
                            )
                        }
                        finish()
                    },
                    onExitHome = {
                        if (isPreviewState) {
                            finish()
                        } else {
                            exitHome()
                        }
                    },
                    onOpenCalendar = { openCalendar(settings.shortcuts.selectedCalendarPackage) },
                    onOpenReminders = { openReminders(settings.shortcuts.selectedReminderPackage) },
                    onOpenNote = ::openPriorityNote
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        targetPackageState = intent?.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        isPreviewState = intent?.getBooleanExtra(EXTRA_IS_PREVIEW, false) ?: false
        intentEpoch++
    }

    private fun exitHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        )
        finish()
    }

    private fun openCalendar(configuredPackage: String) {
        val launchIntent = configuredPackage.takeIf { it.isNotBlank() }
            ?.let { packageManager.getLaunchIntentForPackage(it) }
            ?: Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALENDAR)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        val launched = runCatching {
            startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (launched) {
            finish()
        } else {
            Toast.makeText(this, "No calendar app found. Choose one in Settings.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openReminders(configuredPackage: String) {
        val candidatePackages = buildList {
            if (configuredPackage.isNotBlank()) add(configuredPackage)
            addAll(DEFAULT_REMINDER_PACKAGES)
        }
        val launchIntent = candidatePackages.firstNotNullOfOrNull { pkg ->
            packageManager.getLaunchIntentForPackage(pkg)
        }
        if (launchIntent != null) {
            startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        } else {
            Toast.makeText(this, "Select a Reminders app in MindfulGuard Settings.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openPriorityNote() {
        val uriString = repository.getSnapshot().shortcuts.priorityNoteUri ?: return
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, contentResolver.getType(uri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { startActivity(intent) }.isSuccess
        if (launched) {
            finish()
        } else {
            Toast.makeText(this, "Unable to open the attached priority note.", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "target_package"
        const val EXTRA_IS_PREVIEW = "is_preview"
        private val DEFAULT_REMINDER_PACKAGES = listOf(
            "com.google.android.apps.tasks",
            "com.samsung.android.app.taskedge",
            "com.todoist",
            "com.ticktick.task.android"
        )
    }
}

private enum class InterceptionStep {
    PRIMARY_PAUSE,
    TIME_INTENTION
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InterceptionRoute(
    targetPackage: String,
    intentEpoch: Int,
    theme: ThemeConfig,
    shortcuts: ProductivityShortcuts,
    onContinue: (Int) -> Unit,
    onExitHome: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenNote: () -> Unit
) {
    val context = LocalContext.current
    var step by remember(intentEpoch) { mutableStateOf(InterceptionStep.PRIMARY_PAUSE) }
    var minutes by remember(intentEpoch) { mutableIntStateOf(5) }
    var visible by remember(intentEpoch) { mutableStateOf(false) }

    val appName = remember(targetPackage) {
        if (targetPackage.isBlank()) {
            "this app"
        } else {
            runCatching {
                val info = context.packageManager.getApplicationInfo(targetPackage, 0)
                context.packageManager.getApplicationLabel(info).toString()
            }.getOrElse {
                targetPackage.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() }
            }
        }
    }

    BackHandler {
        if (step == InterceptionStep.TIME_INTENTION) {
            step = InterceptionStep.PRIMARY_PAUSE
        } else {
            onExitHome()
        }
    }

    LaunchedEffect(intentEpoch) { visible = true }
    val infiniteTransition = rememberInfiniteTransition(label = "breathing")
    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathingScale"
    )

    val isDark = theme.background == PopupBackground.OLED_BLACK || theme.background == PopupBackground.CUSTOM_GALLERY
    val textColor = if (isDark) Color(0xFFF3F4F3) else MaterialTheme.colorScheme.onSurface
    val secondaryColor = if (isDark) Color(0xFFB4BBB6) else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = theme.cardShape()
    val hasNote = shortcuts.priorityNoteEnabled && !shortcuts.priorityNoteUri.isNullOrBlank()
    val hasAnyShortcut = shortcuts.calendarEnabled || shortcuts.remindersEnabled || hasNote

    ThemeBackdropBox(
        theme = theme,
        modifier = Modifier.fillMaxSize()
    ) {
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp),
            enter = when (theme.animation) {
                PopupEntrance.GENTLE_FADE_SCALE -> fadeIn(tween(260)) + scaleIn(initialScale = 0.94f)
                PopupEntrance.CALM_BREATHING_PULSE -> fadeIn(tween(340))
                PopupEntrance.SLIDE_UP -> fadeIn(tween(260)) + slideInVertically(initialOffsetY = { it / 6 })
            }
        ) {
            val scaleModifier = if (theme.animation == PopupEntrance.CALM_BREATHING_PULSE) {
                Modifier.graphicsLayer {
                    scaleX = breathingScale
                    scaleY = breathingScale
                }
            } else Modifier

            Surface(
                shape = shape,
                color = theme.cardContainerColor(isDark),
                border = theme.cardBorder(isDark),
                tonalElevation = if (theme.card == PopupCardStyle.ELEVATED_PILL) 8.dp else 0.dp,
                shadowElevation = if (theme.card == PopupCardStyle.ELEVATED_PILL) 12.dp else 0.dp,
                modifier = scaleModifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "step"
                ) { current ->
                    if (current == InterceptionStep.PRIMARY_PAUSE) {
                        Column(
                            Modifier.padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (hasNote && !shortcuts.priorityNoteName.isNullOrBlank()) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        "Priority: ${shortcuts.priorityNoteName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            Text(
                                "IS THAT REALLY WHAT YOU HAVE TAKEN YOUR PHONE FOR?",
                                fontFamily = theme.font.toFontFamily(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                "Opening $appName — choose intentionally.",
                                fontFamily = theme.font.toFontFamily(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryColor,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onExitHome,
                                shape = shape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Text("No, take me back")
                            }
                            if (hasAnyShortcut) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                                    if (shortcuts.calendarEnabled) {
                                        AssistChip(
                                            onClick = onOpenCalendar,
                                            label = { Text("Calendar") },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(16.dp))
                                            }
                                        )
                                    }
                                    if (shortcuts.remindersEnabled) {
                                        AssistChip(
                                            onClick = onOpenReminders,
                                            label = { Text("Reminders") },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.Checklist, null, Modifier.size(16.dp))
                                            }
                                        )
                                    }
                                    if (hasNote) {
                                        AssistChip(
                                            onClick = onOpenNote,
                                            label = { Text("Priority Note") },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.Description, null, Modifier.size(16.dp))
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { step = InterceptionStep.TIME_INTENTION },
                                shape = shape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Yes, continue")
                            }
                        }
                    } else {
                        Column(
                            Modifier.padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                "How many minutes do you intend to spend here?",
                                fontFamily = theme.font.toFontFamily(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor,
                                textAlign = TextAlign.Center
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                                listOf(2, 5, 10, 15, 30).forEach { preset ->
                                    FilterChip(
                                        selected = minutes == preset,
                                        onClick = { minutes = preset },
                                        label = { Text("$preset min") }
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                FilledTonalIconButton(onClick = { minutes-- }, enabled = minutes > 1) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "Decrease minutes")
                                }
                                Text(
                                    "$minutes min",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = textColor
                                )
                                FilledTonalIconButton(onClick = { minutes++ }, enabled = minutes < 120) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Increase minutes")
                                }
                            }
                            Button(
                                onClick = { onContinue(minutes) },
                                shape = shape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Text("Start Intentional Session")
                            }
                            OutlinedButton(
                                onClick = { step = InterceptionStep.PRIMARY_PAUSE },
                                shape = shape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Wait, go back")
                            }
                        }
                    }
                }
            }
        }
    }
}
