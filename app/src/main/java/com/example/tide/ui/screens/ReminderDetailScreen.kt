package com.example.tide.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.viewmodel.ReminderDetailViewModel
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderDetailScreen(
    navController: NavController,
    reminderId: String,
    vm: ReminderDetailViewModel = viewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(reminderId) {
        vm.bind(reminderId)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Reminder Detail") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val reminder = state.reminder
        if (reminder == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                Text("Reminder not found")
            }
            return@Scaffold
        }

        val formatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm") }
        val zoneId = remember { ZoneId.systemDefault() }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(reminder.title, style = MaterialTheme.typography.headlineSmall)
                    Text(reminder.notes ?: "No notes", style = MaterialTheme.typography.bodyMedium)
                    Text("Type: ${reminder.type.name}")
                    Text("Category: ${reminder.category}")
                    Text("Priority: ${reminder.priority.name}")
                    reminder.dueAt?.let {
                        val dueText = it.atZone(zoneId).format(formatter)
                        Text("Start/Due: $dueText")
                    }
                    state.schedule?.let {
                        Text("Recurrence: every ${it.recurrenceRule.interval} ${it.recurrenceRule.unit.name.lowercase()}")
                    }
                    Button(
                        onClick = {
                            navController.navigate(
                                TideRoutes.reminderForm(
                                    mode = "edit",
                                    reminderId = reminder.id
                                )
                            )
                        },
                        modifier = Modifier.padding(top = 12.dp)
                    ) {
                        Text("Edit")
                    }
                }
            }

            item {
                Text(
                    "Scheduled instances",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (state.instances.isEmpty()) {
                item {
                    Text(
                        "No scheduled instances",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            items(state.instances, key = { "instance_${it.instanceId}" }) { instance ->
                val text = instance.scheduledAt
                    .atZone(zoneId)
                    .format(formatter)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text("$text · ${instance.kind.name} · ${instance.status.name}")
                }
            }
        }
    }
}
