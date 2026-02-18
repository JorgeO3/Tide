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
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.*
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
import com.example.tide.ui.theme.spacing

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
                title = { Text(stringResource(R.string.title_one_shot)) }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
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
                        .padding(horizontal = MaterialTheme.spacing.screenPadding)
                        .padding(top = MaterialTheme.spacing.medium),
                    label = { Text("Search one-shot reminders") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
            }

            item {
                Row(
                    modifier = Modifier.padding(horizontal = MaterialTheme.spacing.screenPadding),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                ) {
                    OneShotFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = state.selectedFilter == filter,
                            onClick = { vm.setFilter(filter) },
                            label = { Text(filter.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            shape = MaterialTheme.shapes.small
                        )
                    }
                }
            }

            if (state.reminders.isEmpty()) {
                item {
                    Text(
                        "No one-shot reminders for this filter",
                        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.screenPadding),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Options")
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
