package com.example.tide.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.R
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
    var rollingWindowText by remember { mutableStateOf(state.rollingWindowDays.toString()) }
    var activeTimeField by remember { mutableStateOf<TimeField?>(null) }
    var customOneShotOffsetsText by remember { mutableStateOf(state.customOneShotCadenceOffsets) }
    var customMonthlyOffsetsText by remember { mutableStateOf(state.customMonthlyCadenceOffsets) }
    var customYearlyOffsetsText by remember { mutableStateOf(state.customYearlyCadenceOffsets) }

    LaunchedEffect(state.rollingWindowDays) {
        rollingWindowText = state.rollingWindowDays.toString()
    }
    LaunchedEffect(state.customOneShotCadenceOffsets) {
        customOneShotOffsetsText = state.customOneShotCadenceOffsets
    }
    LaunchedEffect(state.customMonthlyCadenceOffsets) {
        customMonthlyOffsetsText = state.customMonthlyCadenceOffsets
    }
    LaunchedEffect(state.customYearlyCadenceOffsets) {
        customYearlyOffsetsText = state.customYearlyCadenceOffsets
    }

    LaunchedEffect(vm) {
        vm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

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
            title = { Text("Select time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = LocalTime.of(pickerState.hour, pickerState.minute)
                        when (field) {
                            TimeField.QUIET_START -> vm.updateQuietHoursStart(value)
                            TimeField.QUIET_END -> vm.updateQuietHoursEnd(value)
                            TimeField.DEFAULT_TIME -> vm.updateDefaultTime(value)
                        }
                        activeTimeField = null
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { activeTimeField = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.settings_title)) }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                OutlinedCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Quiet Hours", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Start: ${formatTime(state.quietHoursStart)}")
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { activeTimeField = TimeField.QUIET_START }) { Text("Change") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("End: ${formatTime(state.quietHoursEnd)}")
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { activeTimeField = TimeField.QUIET_END }) { Text("Change") }
                        }
                        Text("Semantics", style = MaterialTheme.typography.titleSmall)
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
                }
            }

            item {
                OutlinedCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Default Reminder Time", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(formatTime(state.defaultTime))
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { activeTimeField = TimeField.DEFAULT_TIME }) { Text("Change") }
                        }
                    }
                }
            }

            item {
                OutlinedCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Rolling Window", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = rollingWindowText,
                            onValueChange = { rollingWindowText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Days (7-365)") },
                            singleLine = true
                        )
                        Button(onClick = { vm.updateRollingWindowDays(rollingWindowText) }) {
                            Text("Save window")
                        }
                    }
                }
            }

            item {
                CadenceSelectorCard(
                    title = "Default one-shot cadence",
                    selected = state.defaultOneShotCadence,
                    customOffsets = customOneShotOffsetsText,
                    onSelect = vm::updateOneShotCadence,
                    onCustomOffsetsChange = { customOneShotOffsetsText = it },
                    onSaveCustomOffsets = { vm.updateCustomOneShotOffsets(customOneShotOffsetsText) }
                )
            }
            item {
                CadenceSelectorCard(
                    title = "Default monthly cadence",
                    selected = state.defaultMonthlyCadence,
                    customOffsets = customMonthlyOffsetsText,
                    onSelect = vm::updateMonthlyCadence,
                    onCustomOffsetsChange = { customMonthlyOffsetsText = it },
                    onSaveCustomOffsets = { vm.updateCustomMonthlyOffsets(customMonthlyOffsetsText) }
                )
            }
            item {
                CadenceSelectorCard(
                    title = "Default yearly cadence",
                    selected = state.defaultYearlyCadence,
                    customOffsets = customYearlyOffsetsText,
                    onSelect = vm::updateYearlyCadence,
                    onCustomOffsetsChange = { customYearlyOffsetsText = it },
                    onSaveCustomOffsets = { vm.updateCustomYearlyOffsets(customYearlyOffsetsText) }
                )
            }

            item {
                OutlinedCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Notification shortcuts", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            }
                        ) { Text("Open app notifications") }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Button(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        putExtra(
                                            Settings.EXTRA_CHANNEL_ID,
                                            TideNotificationManager.CHANNEL_REMINDERS_NORMAL
                                        )
                                    }
                                    context.startActivity(intent)
                                }
                            ) { Text("Open normal channel") }

                            Button(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        putExtra(
                                            Settings.EXTRA_CHANNEL_ID,
                                            TideNotificationManager.CHANNEL_REMINDERS_IMPORTANT
                                        )
                                    }
                                    context.startActivity(intent)
                                }
                            ) { Text("Open important channel") }
                        }
                    }
                }
            }

            item {
                NavigationCard(
                    title = "Cadence Presets",
                    onClick = { navController.navigate(TideRoutes.CADENCE_PRESETS) }
                )
            }
            item {
                NavigationCard(
                    title = "Reliability Status",
                    onClick = { navController.navigate(TideRoutes.RELIABILITY_STATUS) }
                )
            }
            item {
                NavigationCard(
                    title = "Export/Import",
                    onClick = { navController.navigate(TideRoutes.EXPORT_IMPORT) }
                )
            }

            if (state.debugMode) {
                item {
                    NavigationCard(
                        title = "Event Log Viewer",
                        onClick = { navController.navigate(TideRoutes.EVENT_LOG) }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = state.debugMode,
                            onClick = { vm.updateDebugMode(!state.debugMode) }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Debug Mode")
                    Spacer(Modifier.weight(1f))
                    Switch(
                        checked = state.debugMode,
                        onCheckedChange = vm::updateDebugMode
                    )
                }
            }
        }
    }
}

@Composable
private fun CadenceSelectorCard(
    title: String,
    selected: String,
    customOffsets: String,
    onSelect: (String) -> Unit,
    onCustomOffsetsChange: (String) -> Unit,
    onSaveCustomOffsets: () -> Unit
) {
    val options = listOf("gentle", "normal", "strict", "custom")
    OutlinedCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { option ->
                    FilterChip(
                        selected = selected.equals(option, ignoreCase = true),
                        onClick = { onSelect(option) },
                        label = {
                            Text(option.replaceFirstChar { it.uppercase() })
                        }
                    )
                }
            }
            if (selected.equals("custom", ignoreCase = true)) {
                OutlinedTextField(
                    value = customOffsets,
                    onValueChange = onCustomOffsetsChange,
                    label = { Text("Offsets (e.g. -30d,-7d,-1d,0h)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Button(onClick = onSaveCustomOffsets) {
                    Text("Save custom offsets")
                }
            }
        }
    }
}

@Composable
private fun NavigationCard(
    title: String,
    onClick: () -> Unit
) {
    OutlinedCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Navigate")
        }
    }
}

private fun formatTime(value: LocalTime): String {
    return value.format(SETTINGS_TIME_FORMATTER)
}

private val SETTINGS_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
