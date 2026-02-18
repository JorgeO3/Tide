package com.example.tide.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.R
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.viewmodel.HomeViewModel
import com.example.tide.ui.viewmodel.HomeWeeklyItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    navController: NavController,
    vm: HomeViewModel = viewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.home_title)) }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 12.dp,
                    end = 16.dp,
                    bottom = 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.reliabilityBanner?.let { banner ->
                    item(contentType = "reliability") {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { navController.navigate(TideRoutes.RELIABILITY_STATUS) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(banner.title, style = MaterialTheme.typography.titleMedium)
                                Text(banner.message, style = MaterialTheme.typography.bodyMedium)
                                TextButton(
                                    onClick = { navController.navigate(TideRoutes.RELIABILITY_STATUS) }
                                ) {
                                    Text("Open reliability status")
                                }
                            }
                        }
                    }
                }

                item(contentType = "next_header") {
                    SectionHeader(text = stringResource(R.string.next_up))
                }

                if (state.nextUp.isEmpty()) {
                    item(contentType = "next_empty") {
                        Text(
                            text = "No upcoming reminders",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(
                    items = state.nextUp,
                    key = { "next_${it.instanceId}" },
                    contentType = { "next_item" }
                ) { reminder ->
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { navController.navigate(TideRoutes.reminderDetail(reminder.reminderId)) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(reminder.title, style = MaterialTheme.typography.titleMedium)
                            Text(reminder.dueText, style = MaterialTheme.typography.bodyMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)
                            ) {
                                TextButton(
                                    onClick = {
                                        vm.markDone(reminder.instanceId, reminder.reminderId, reminder.title)
                                    }
                                ) { Text("Done") }
                                TextButton(
                                    onClick = {
                                        vm.snooze(reminder.instanceId, reminder.reminderId, reminder.title)
                                    }
                                ) { Text("Snooze") }
                                TextButton(
                                    onClick = {
                                        navController.navigate(
                                            TideRoutes.reminderForm(
                                                mode = "edit",
                                                reminderId = reminder.reminderId
                                            )
                                        )
                                    }
                                ) { Text("Edit") }
                            }
                        }
                    }
                }

                item(contentType = "weekly_header") {
                    SectionHeader(text = stringResource(R.string.this_week))
                }

                if (state.weekly.isEmpty()) {
                    item(contentType = "weekly_empty") {
                        Text(
                            text = "No recurring reminders this week",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(
                    items = state.weekly,
                    key = { "weekly_${it.nextInstanceId}" },
                    contentType = { "weekly_item" }
                ) { reminder ->
                    WeeklyReminderItem(
                        reminder = reminder,
                        onMarkDone = {
                            vm.markDone(reminder.nextInstanceId, reminder.reminderId, reminder.title)
                        },
                        onSkipWeek = {
                            vm.skipThisWeek(reminder.nextInstanceId, reminder.reminderId, reminder.title)
                        },
                        onEdit = {
                            navController.navigate(
                                TideRoutes.reminderForm(
                                    mode = "edit",
                                    reminderId = reminder.reminderId
                                )
                            )
                        }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun WeeklyReminderItem(
    reminder: HomeWeeklyItem,
    onMarkDone: () -> Unit,
    onSkipWeek: () -> Unit,
    onEdit: () -> Unit
) {
    var expanded by remember(reminder.reminderId) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(reminder.title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = reminder.scheduleText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(contentAlignment = Alignment.Center) {
            IconButton(onClick = { expanded = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Options")
            }
            if (expanded) {
                DropdownMenu(
                    expanded = true,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Mark done") },
                        onClick = {
                            expanded = false
                            onMarkDone()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Skip this week") },
                        onClick = {
                            expanded = false
                            onSkipWeek()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        onClick = {
                            expanded = false
                            onEdit()
                        }
                    )
                }
            }
        }
    }
}
