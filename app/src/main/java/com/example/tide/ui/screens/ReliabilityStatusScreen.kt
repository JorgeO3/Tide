package com.example.tide.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.R
import com.example.tide.ui.viewmodel.ReliabilityViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReliabilityStatusScreen(
    navController: NavController,
    vm: ReliabilityViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(Unit) {
        vm.refreshStatus()
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.reliability_status_title)) }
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
                Card {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Exact Alarms", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (state.canScheduleExactAlarms) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (state.canScheduleExactAlarms) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (state.canScheduleExactAlarms) {
                                    stringResource(R.string.reliability_exact_alarms_granted)
                                } else {
                                    stringResource(R.string.reliability_exact_alarms_denied)
                                }
                            )
                        }
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    context.startActivity(intent)
                                }
                            }
                        ) {
                            Text("Open Exact Alarm Settings")
                        }
                    }
                }
            }

            item {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Notifications", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (state.notificationsEnabled) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (state.notificationsEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (state.notificationsEnabled) {
                                    stringResource(R.string.reliability_notifications_granted)
                                } else {
                                    stringResource(R.string.reliability_notifications_denied)
                                }
                            )
                        }
                        state.channelDiagnostics.forEach { channel ->
                            Text(
                                text = "• ${channel.name}: ${channelImportanceText(channel.importance)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            }
                        ) {
                            Text("Open Notification Settings")
                        }
                    }
                }
            }

            item {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Battery Optimization", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (state.isIgnoringBatteryOptimizations) {
                                "Not optimized for battery restrictions"
                            } else {
                                "Battery optimization is enabled; background delivery can be delayed"
                            }
                        )
                        Button(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        ) {
                            Text("Open Battery Settings")
                        }
                    }
                }
            }

            item {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Force-stop Detection", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (state.wasForceStopped) {
                                "Force-stop likely detected. Alarms/jobs do not run until app is opened again."
                            } else {
                                "No recent force-stop signal detected."
                            }
                        )
                    }
                }
            }

            item {
                Card {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Last Audit Run", style = MaterialTheme.typography.titleMedium)
                        Text(state.lastAuditText)
                        Text("Upcoming scheduled notifications: ${state.upcomingCount}")
                    }
                }
            }

            item {
                Card {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Self-Check Tools", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = vm::sendTestNotification,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.reliability_test_notification))
                        }
                        Button(
                            onClick = vm::scheduleTestAlarm,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.reliability_test_alarm))
                        }
                        Button(
                            onClick = vm::reconcileNow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.reliability_reconcile_now))
                        }
                    }
                }
            }
        }
    }
}

private fun channelImportanceText(importance: Int): String {
    return when (importance) {
        android.app.NotificationManager.IMPORTANCE_NONE -> "Muted"
        android.app.NotificationManager.IMPORTANCE_MIN -> "Min"
        android.app.NotificationManager.IMPORTANCE_LOW -> "Low"
        android.app.NotificationManager.IMPORTANCE_DEFAULT -> "Default"
        android.app.NotificationManager.IMPORTANCE_HIGH -> "High"
        android.app.NotificationManager.IMPORTANCE_MAX -> "Max"
        else -> "Unknown"
    }
}
