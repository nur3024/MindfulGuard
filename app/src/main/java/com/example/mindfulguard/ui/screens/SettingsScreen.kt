package com.example.mindfulguard.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mindfulguard.data.InstalledApp
import com.example.mindfulguard.data.ProductivityShortcuts

@Composable
fun SettingsScreen(
    guardEnabled: Boolean,
    apps: List<InstalledApp>,
    shortcuts: ProductivityShortcuts,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onGuardAction: () -> Unit,
    onToggleApp: (String, Boolean) -> Unit,
    onShortcutsChange: (ProductivityShortcuts) -> Unit,
    onPickNote: () -> Unit,
    onClearNote: () -> Unit,
    onPickCalendar: () -> Unit,
    onPickReminders: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filteredApps = remember(apps, searchQuery) {
        val query = searchQuery.trim()
        if (query.isEmpty()) apps else apps.filter {
            it.name.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
        }
    }

    val calendarLabel = remember(apps, shortcuts.selectedCalendarPackage) {
        resolvePackageLabel(apps, shortcuts.selectedCalendarPackage, "Default Calendar")
    }
    val remindersLabel = remember(apps, shortcuts.selectedReminderPackage) {
        resolvePackageLabel(apps, shortcuts.selectedReminderPackage, "Choose package")
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "guard") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (guardEnabled) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (guardEnabled) Icons.Outlined.Shield else Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (guardEnabled) "Background Guard Active" else "Needs Accessibility Permission",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (guardEnabled) "Event-driven pause for selected apps."
                            else "Enable the MindfulGuard App Guard service.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(onClick = onGuardAction) {
                        Text(if (guardEnabled) "Manage" else "Enable")
                    }
                }
            }
        }

        item(key = "shortcuts") {
            OutlinedCard(shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Productivity Redirects", style = MaterialTheme.typography.titleMedium)
                    ShortcutToggleRow(
                        icon = Icons.Outlined.CalendarMonth,
                        title = "Calendar App",
                        value = calendarLabel,
                        enabled = shortcuts.calendarEnabled,
                        onToggle = { onShortcutsChange(shortcuts.copy(calendarEnabled = it)) },
                        onPick = onPickCalendar
                    )
                    ShortcutToggleRow(
                        icon = Icons.Outlined.Checklist,
                        title = "Reminders & Tasks",
                        value = remindersLabel,
                        enabled = shortcuts.remindersEnabled,
                        onToggle = { onShortcutsChange(shortcuts.copy(remindersEnabled = it)) },
                        onPick = onPickReminders
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Priority Note", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = shortcuts.priorityNoteEnabled,
                            onCheckedChange = { onShortcutsChange(shortcuts.copy(priorityNoteEnabled = it)) }
                        )
                    }
                    AnimatedVisibility(shortcuts.priorityNoteEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                shortcuts.priorityNoteName ?: "No file attached",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = onPickNote) {
                                    Icon(Icons.Outlined.AttachFile, contentDescription = null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (shortcuts.priorityNoteUri != null) "Change file" else "Attach note or PDF")
                                }
                                if (shortcuts.priorityNoteUri != null) {
                                    TextButton(onClick = onClearNote) {
                                        Text("Remove")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search installed apps") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
        }

        items(filteredApps, key = { it.packageName }) { app ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (app.icon != null) {
                        Image(
                            bitmap = app.icon,
                            contentDescription = null,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(42.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(app.name.take(2).uppercase(), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(checked = app.isMonitored, onCheckedChange = { onToggleApp(app.packageName, it) })
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

private fun resolvePackageLabel(
    apps: List<InstalledApp>,
    packageName: String,
    fallback: String
): String {
    if (packageName.isBlank()) return fallback
    return apps.firstOrNull { it.packageName == packageName }?.name ?: packageName
}

@Composable
private fun ShortcutToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onPick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (enabled) {
                Box {
                    Text(
                        "$value ▾",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { menuExpanded = true }
                    )
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Browse installed apps") }, onClick = {
                            menuExpanded = false
                            onPick()
                        })
                    }
                }
            }
        }
        Switch(checked = enabled, onCheckedChange = onToggle)
    }
}
