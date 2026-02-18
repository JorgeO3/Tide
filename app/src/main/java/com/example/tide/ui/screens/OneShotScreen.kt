package com.example.tide.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.R
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.viewmodel.OneShotFilter
import com.example.tide.ui.viewmodel.OneShotReminderItem
import com.example.tide.ui.viewmodel.OneShotViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneShotScreen(
    navController: NavController,
    vm: OneShotViewModel = viewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.one_shot_title)) }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = vm::updateSearchQuery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp),
                    label = { Text("Search one-shot reminders") },
                    singleLine = true
                )
            }

            item {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.selectedFilter == OneShotFilter.UPCOMING,
                        onClick = { vm.setFilter(OneShotFilter.UPCOMING) },
                        label = { Text("Upcoming") }
                    )
                    FilterChip(
                        selected = state.selectedFilter == OneShotFilter.COMPLETED,
                        onClick = { vm.setFilter(OneShotFilter.COMPLETED) },
                        label = { Text("Completed") }
                    )
                    FilterChip(
                        selected = state.selectedFilter == OneShotFilter.MISSED,
                        onClick = { vm.setFilter(OneShotFilter.MISSED) },
                        label = { Text("Missed") }
                    )
                }
            }

            if (state.reminders.isEmpty()) {
                item {
                    Text(
                        "No one-shot reminders for this filter",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            items(
                items = state.reminders,
                key = { "one_${it.id}" },
                contentType = { "one_shot_item" }
            ) { reminder ->
                OneShotReminderRow(
                    reminder = reminder,
                    onEdit = {
                        navController.navigate(
                            TideRoutes.reminderForm(
                                mode = "edit",
                                reminderId = reminder.id
                            )
                        )
                    },
                    onDelete = {
                        vm.deleteReminder(reminder.id, reminder.title)
                    }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun OneShotReminderRow(
    reminder: OneShotReminderItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember(reminder.id) { mutableStateOf(false) }

    ListItem(
        headlineContent = { Text(reminder.title) },
        supportingContent = {
            Text(
                reminder.notes ?: buildString {
                    append("Due: ")
                    append(reminder.dueText)
                }
            )
        },
        trailingContent = {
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
                            text = { Text("Edit") },
                            onClick = {
                                expanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = {
                                expanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    )
}
