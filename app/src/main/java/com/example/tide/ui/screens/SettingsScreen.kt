package com.example.tide.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.ui.theme.extendedColorScheme
import com.example.tide.ui.theme.spacing
import com.example.tide.settings.QuietHoursMode
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.viewmodel.SettingsViewModel
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class TimeField {
    QUIET_START,
    QUIET_END,
    DEFAULT_TIME
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    vm: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    
    var activeTimeField by remember { mutableStateOf<TimeField?>(null) }
    var showRollingWindowDialog by remember { mutableStateOf(false) }

    LaunchedEffect(vm) {
        vm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    // Time Picker Dialog
    activeTimeField?.let { field ->
        val initialTime = when (field) {
            TimeField.QUIET_START -> state.quietHoursStart
            TimeField.QUIET_END -> state.quietHoursEnd
            TimeField.DEFAULT_TIME -> state.defaultTime
        }
        val pickerState = rememberTimePickerState(
            initialHour = initialTime.hour,
            initialMinute = initialTime.minute,
            is24Hour = state.use24HourFormat
        )
        AlertDialog(
            onDismissRequest = { activeTimeField = null },
            confirmButton = {
                TextButton(onClick = {
                    val value = LocalTime.of(pickerState.hour, pickerState.minute)
                    when (field) {
                        TimeField.QUIET_START -> vm.updateQuietHoursStart(value)
                        TimeField.QUIET_END -> vm.updateQuietHoursEnd(value)
                        TimeField.DEFAULT_TIME -> vm.updateDefaultTime(value)
                    }
                    activeTimeField = null
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { activeTimeField = null }) { Text("Cancel") }
            },
            title = { Text("Select Time") },
            text = { 
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = pickerState) 
                }
            }
        )
    }

    // Rolling Window Dialog
    if (showRollingWindowDialog) {
        var text by remember { mutableStateOf(state.rollingWindowDays.toString()) }
        AlertDialog(
            onDismissRequest = { showRollingWindowDialog = false },
            title = { Text("Rolling Window") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("How many days in the future to schedule reminders.", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Days (7-365)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateRollingWindowDays(text)
                    showRollingWindowDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRollingWindowDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            SettingsTopBar()
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            item {
                SettingsSection(title = "General") {
                    SettingsItem(
                        icon = Icons.Rounded.Schedule,
                        title = "Time Format",
                        subtitle = if (state.use24HourFormat) "24-hour clock (13:00)" else "12-hour clock (1:00 PM)"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                            FilterChip(
                                selected = state.use24HourFormat,
                                onClick = { vm.updateTimeFormat(true) },
                                label = { Text("24h") },
                                shape = MaterialTheme.shapes.small
                            )
                            FilterChip(
                                selected = !state.use24HourFormat,
                                onClick = { vm.updateTimeFormat(false) },
                                label = { Text("12h") },
                                shape = MaterialTheme.shapes.small
                            )
                        }
                    }

                    SettingsItem(
                        icon = Icons.Rounded.Bedtime,
                        title = "Quiet Hours",
                        subtitle = "${formatTime(state.quietHoursStart, state.use24HourFormat)} - ${formatTime(state.quietHoursEnd, state.use24HourFormat)}",
                        onClick = { activeTimeField = TimeField.QUIET_START }
                    )
                    
                    SettingsItem(
                        icon = Icons.Rounded.NotificationsPaused,
                        title = "Quiet Mode",
                        subtitle = if (state.quietHoursMode == QuietHoursMode.SILENT) "Mute notifications" else "Delay until morning"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                            FilterChip(
                                selected = state.quietHoursMode == QuietHoursMode.SILENT,
                                onClick = { vm.updateQuietHoursMode(QuietHoursMode.SILENT) },
                                label = { Text("Silent") },
                                shape = MaterialTheme.shapes.small
                            )
                            FilterChip(
                                selected = state.quietHoursMode == QuietHoursMode.DELAY,
                                onClick = { vm.updateQuietHoursMode(QuietHoursMode.DELAY) },
                                label = { Text("Delay") },
                                shape = MaterialTheme.shapes.small
                            )
                        }
                    }

                    SettingsItem(
                        icon = Icons.Rounded.Alarm,
                        title = "Default Reminder Time",
                        subtitle = formatTime(state.defaultTime, state.use24HourFormat),
                        onClick = { activeTimeField = TimeField.DEFAULT_TIME }
                    )

                    SettingsItem(
                        icon = Icons.Rounded.Timeline,
                        title = "Rolling Window",
                        subtitle = "${state.rollingWindowDays} days pre-scheduled",
                        onClick = { showRollingWindowDialog = true }
                    )
                }
            }

            item {
                SettingsSection(title = "Default Cadences") {
                    CadenceSettingsRow(
                        title = "One-shot",
                        selected = state.defaultOneShotCadence,
                        onSelect = vm::updateOneShotCadence,
                        customValue = state.customOneShotCadenceOffsets,
                        onCustomSave = vm::updateCustomOneShotOffsets
                    )
                    CadenceSettingsRow(
                        title = "Monthly",
                        selected = state.defaultMonthlyCadence,
                        onSelect = vm::updateMonthlyCadence,
                        customValue = state.customMonthlyCadenceOffsets,
                        onCustomSave = vm::updateCustomMonthlyOffsets
                    )
                    CadenceSettingsRow(
                        title = "Yearly",
                        selected = state.defaultYearlyCadence,
                        onSelect = vm::updateYearlyCadence,
                        customValue = state.customYearlyCadenceOffsets,
                        onCustomSave = vm::updateCustomYearlyOffsets
                    )
                }
            }

            item {
                SettingsSection(title = "System & Data") {
                    SettingsActionItem(
                        icon = Icons.Rounded.Notifications,
                        title = "App Notification Settings",
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            context.startActivity(intent)
                        }
                    )
                    
                    SettingsActionItem(
                        icon = Icons.Rounded.Backup,
                        title = "Export / Import Data",
                        onClick = { navController.navigate(TideRoutes.EXPORT_IMPORT) }
                    )
                    
                    SettingsActionItem(
                        icon = Icons.Rounded.HealthAndSafety,
                        title = "Reliability Status",
                        onClick = { navController.navigate(TideRoutes.RELIABILITY_STATUS) }
                    )
                }
            }

            item {
                SettingsSection(title = "Advanced") {
                    SettingsActionItem(
                        icon = Icons.Rounded.Tune,
                        title = "Cadence Presets",
                        onClick = { navController.navigate(TideRoutes.CADENCE_PRESETS) }
                    )

                    SettingsItem(
                        icon = Icons.Rounded.BugReport,
                        title = "Debug Mode",
                        subtitle = "Enable advanced logging and event viewer"
                    ) {
                        Switch(
                            checked = state.debugMode,
                            onCheckedChange = vm::updateDebugMode
                        )
                    }

                    if (state.debugMode) {
                        SettingsActionItem(
                            icon = Icons.Rounded.History,
                            title = "View Event Log",
                            onClick = { navController.navigate(TideRoutes.EVENT_LOG) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTopBar() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                start = MaterialTheme.spacing.screenPadding,
                end = MaterialTheme.spacing.screenPadding,
                top = MaterialTheme.spacing.large,
                bottom = MaterialTheme.spacing.small
            )
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Customize your tide experience",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = MaterialTheme.spacing.large)
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = MaterialTheme.spacing.screenPadding, vertical = MaterialTheme.spacing.small)
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.large),
            color = MaterialTheme.extendedColorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large
        ) {
            Column(modifier = Modifier.padding(vertical = MaterialTheme.spacing.small), content = content)
        }
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(horizontal = MaterialTheme.spacing.screenPadding, vertical = MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        
        trailingContent?.invoke()
    }
}

@Composable
private fun SettingsActionItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    SettingsItem(
        icon = icon,
        title = title,
        onClick = onClick,
        trailingContent = {
            Icon(
                Icons.Rounded.ChevronRight,
                null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
    )
}

@Composable
private fun CadenceSettingsRow(
    title: String,
    selected: String,
    onSelect: (String) -> Unit,
    customValue: String,
    onCustomSave: (String) -> Unit
) {
    var showCustomDialog by remember { mutableStateOf(false) }
    
    if (showCustomDialog) {
        var text by remember { mutableStateOf(customValue) }
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Custom $title Cadence") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Offsets (e.g. -1d, 0h)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCustomSave(text)
                    showCustomDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            }
        )
    }

    SettingsItem(
        icon = when(title.lowercase()) {
            "one-shot" -> Icons.Rounded.Bolt
            "monthly" -> Icons.Rounded.CalendarViewMonth
            else -> Icons.AutoMirrored.Rounded.EventNote
        },
        title = title,
        subtitle = "Current: ${selected.replaceFirstChar { it.uppercase() }}"
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
            listOf("gentle", "normal", "strict", "custom").forEach { option ->
                val isSelected = selected.equals(option, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer 
                            else Color.Transparent
                        )
                        .clickable { 
                            if (option == "custom") showCustomDialog = true
                            onSelect(option) 
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (option == "custom") "Edit" else option.take(1).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer 
                                else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun formatTime(value: LocalTime, use24h: Boolean): String {
    val pattern = if (use24h) "HH:mm" else "h:mm a"
    return value.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}
