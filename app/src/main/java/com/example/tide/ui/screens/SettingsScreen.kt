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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.*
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
import com.example.tide.scheduler.TideNotificationManager
import com.example.tide.settings.QuietHoursMode
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.viewmodel.SettingsViewModel
import java.time.LocalTime
import java.time.format.DateTimeFormatter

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
            is24Hour = true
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
                        singleLine = true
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
                        icon = Icons.Default.NightsStay,
                        title = "Quiet Hours",
                        subtitle = "${formatTime(state.quietHoursStart)} - ${formatTime(state.quietHoursEnd)}",
                        onClick = { activeTimeField = TimeField.QUIET_START }
                    )
                    
                    SettingsItem(
                        icon = Icons.Default.SettingsVoice,
                        title = "Quiet Mode",
                        subtitle = if (state.quietHoursMode == QuietHoursMode.SILENT) "Mute notifications" else "Delay until morning"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.quietHoursMode == QuietHoursMode.SILENT,
                                onClick = { vm.updateQuietHoursMode(QuietHoursMode.SILENT) },
                                label = { Text("Silent") }
                            )
                            FilterChip(
                                selected = state.quietHoursMode == QuietHoursMode.DELAY,
                                onClick = { vm.updateQuietHoursMode(QuietHoursMode.DELAY) },
                                label = { Text("Delay") }
                            )
                        }
                    }

                    SettingsItem(
                        icon = Icons.Default.Schedule,
                        title = "Default Reminder Time",
                        subtitle = formatTime(state.defaultTime),
                        onClick = { activeTimeField = TimeField.DEFAULT_TIME }
                    )

                    SettingsItem(
                        icon = Icons.Default.DateRange,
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
                        icon = Icons.Default.NotificationsActive,
                        title = "App Notification Settings",
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            context.startActivity(intent)
                        }
                    )
                    
                    SettingsActionItem(
                        icon = Icons.Default.SyncAlt,
                        title = "Export / Import Data",
                        onClick = { navController.navigate(TideRoutes.EXPORT_IMPORT) }
                    )
                    
                    SettingsActionItem(
                        icon = Icons.Default.HealthAndSafety,
                        title = "Reliability Status",
                        onClick = { navController.navigate(TideRoutes.RELIABILITY_STATUS) }
                    )
                }
            }

            item {
                SettingsSection(title = "Advanced") {
                    SettingsActionItem(
                        icon = Icons.Default.Tune,
                        title = "Cadence Presets",
                        onClick = { navController.navigate(TideRoutes.CADENCE_PRESETS) }
                    )

                    SettingsItem(
                        icon = Icons.Default.BugReport,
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
                            icon = Icons.Default.History,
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
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp) // Fixed syntax
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold, // Standardized
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Customize your tide experience",
            style = MaterialTheme.typography.labelLarge, // Standardized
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
            .padding(top = 16.dp)
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp), content = content)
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
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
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
                fontWeight = FontWeight.Medium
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
                Icons.AutoMirrored.Filled.ArrowForward,
                null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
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
                    modifier = Modifier.fillMaxWidth()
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
            "one-shot" -> Icons.Default.FlashOn
            "monthly" -> Icons.Default.CalendarViewMonth
            else -> Icons.AutoMirrored.Filled.EventNote
        },
        title = title,
        subtitle = "Current: ${selected.replaceFirstChar { it.uppercase() }}"
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (option == "custom") "Edit" else option.take(1).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer 
                                else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun formatTime(value: LocalTime): String {
    return value.format(DateTimeFormatter.ofPattern("HH:mm"))
}