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
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlinx.coroutines.delay

class InterceptionActivity : ComponentActivity() {
    private val repository by lazy { (application as MindfulGuardApplication).settingsRepository }
    private var targetPackageState by mutableStateOf("")
    private var isPreviewState by mutableStateOf(false)
    private var sessionEndedState by mutableStateOf(false)
    private var sessionMinutesState by mutableIntStateOf(0)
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
                    sessionEnded = sessionEndedState,
                    sessionMinutes = sessionMinutesState,
                    theme = settings.theme,
                    shortcuts = settings.shortcuts,
                    onContinue = { minutes ->
                        if (!isPreviewState && targetPackageState.isNotBlank()) {
                            repository.startSession(targetPackageState, minutes)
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
        sessionEndedState = intent?.getBooleanExtra(EXTRA_SESSION_ENDED, false) ?: false
        sessionMinutesState = intent?.getIntExtra(EXTRA_SESSION_MINUTES, 0) ?: 0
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
        const val EXTRA_SESSION_ENDED = "session_ended"
        const val EXTRA_SESSION_MINUTES = "session_minutes"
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

private const val EXIT_MILLIS = 180

/** A ring that quietly runs out once, then stops drawing new frames. */
@Composable
private fun SessionEndedRing(color: Color, trackColor: Color) {
    val remaining = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        remaining.animateTo(0f, tween(1400, delayMillis = 200, easing = FastOutSlowInEasing))
    }
    Canvas(Modifier.size(56.dp).padding(3.dp)) {
        val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(trackColor, style = stroke)
        if (remaining.value > 0f) {
            drawArc(color, startAngle = -90f, sweepAngle = 360f * remaining.value, useCenter = false, style = stroke)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InterceptionRoute(
    targetPackage: String,
    intentEpoch: Int,
    sessionEnded: Boolean,
    sessionMinutes: Int,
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
    var minutes by remember(intentEpoch) { mutableIntStateOf(if (sessionEnded) 2 else 5) }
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

    // Let the card settle away before the activity closes.
    var pendingExit by remember(intentEpoch) { mutableStateOf<(() -> Unit)?>(null) }
    val leave: (() -> Unit) -> Unit = { action ->
        if (pendingExit == null) {
            pendingExit = action
            visible = false
        }
    }
    LaunchedEffect(pendingExit) {
        pendingExit?.let { action ->
            delay(EXIT_MILLIS.toLong())
            action()
        }
    }

    BackHandler {
        if (step == InterceptionStep.TIME_INTENTION) {
            step = InterceptionStep.PRIMARY_PAUSE
        } else {
            leave(onExitHome)
        }
    }

    LaunchedEffect(intentEpoch) { visible = true }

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
                PopupEntrance.GENTLE_FADE_SCALE -> fadeIn(tween(220)) + scaleIn(
                    spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                    initialScale = 0.92f
                )
                PopupEntrance.CALM_BREATHING_PULSE -> fadeIn(tween(340))
                PopupEntrance.SLIDE_UP -> fadeIn(tween(220)) + slideInVertically(
                    spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                ) { it / 5 }
            },
            exit = fadeOut(tween(EXIT_MILLIS)) + scaleOut(tween(EXIT_MILLIS), targetScale = 0.96f)
        ) {
            val scaleModifier = if (theme.animation == PopupEntrance.CALM_BREATHING_PULSE) {
                // Created only for this theme so other themes go fully idle once settled.
                val breathingScale by rememberInfiniteTransition(label = "breathing").animateFloat(
                    initialValue = 1f,
                    targetValue = 1.02f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(3400, easing = EaseInOutSine),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "breathingScale"
                )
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
                    transitionSpec = {
                        val direction = if (targetState == InterceptionStep.TIME_INTENTION) 1 else -1
                        (fadeIn(tween(220, delayMillis = 60)) +
                            slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { direction * it / 8 })
                            .togetherWith(
                                fadeOut(tween(120)) + slideOutHorizontally(tween(180)) { -direction * it / 8 }
                            )
                            .using(SizeTransform(clip = false) { _, _ -> spring(stiffness = Spring.StiffnessMediumLow) })
                    },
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
                            if (sessionEnded) {
                                SessionEndedRing(
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = secondaryColor.copy(alpha = 0.25f)
                                )
                            }
                            Text(
                                when {
                                    !sessionEnded -> "IS THAT REALLY WHAT YOU HAVE TAKEN YOUR PHONE FOR?"
                                    sessionMinutes == 1 -> "Your 1 minute is up"
                                    sessionMinutes > 1 -> "Your $sessionMinutes minutes are up"
                                    else -> "Your time is up"
                                },
                                fontFamily = theme.font.toFontFamily(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                if (sessionEnded) {
                                    "You planned this pause when you opened $appName. A good moment to step back."
                                } else {
                                    "Opening $appName — choose intentionally."
                                },
                                fontFamily = theme.font.toFontFamily(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryColor,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { leave(onExitHome) },
                                shape = shape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Text(if (sessionEnded) "Step back" else "No, take me back")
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
                                Text(if (sessionEnded) "I need a little longer" else "Yes, continue")
                            }
                        }
                    } else {
                        Column(
                            Modifier.padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                if (sessionEnded) {
                                    "How many more minutes do you need?"
                                } else {
                                    "How many minutes do you intend to spend here?"
                                },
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
                                AnimatedContent(
                                    targetState = minutes,
                                    transitionSpec = {
                                        val direction = if (targetState > initialState) 1 else -1
                                        (fadeIn(tween(160)) + slideInVertically(tween(200)) { direction * it / 2 })
                                            .togetherWith(
                                                fadeOut(tween(100)) + slideOutVertically(tween(200)) { -direction * it / 2 }
                                            )
                                            .using(SizeTransform(clip = false))
                                    },
                                    label = "minutes"
                                ) { value ->
                                    Text(
                                        "$value min",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = textColor
                                    )
                                }
                                FilledTonalIconButton(onClick = { minutes++ }, enabled = minutes < 120) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Increase minutes")
                                }
                            }
                            Button(
                                onClick = { leave { onContinue(minutes) } },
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
