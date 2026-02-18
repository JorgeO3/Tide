package com.example.tide.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import com.example.tide.ui.viewmodel.RecurringReminderItem
import com.example.tide.ui.viewmodel.RecurringViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(
    navController: NavController,
    vm: RecurringViewModel = viewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.recurring_title)) }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.sections.isEmpty()) {
                item { Text("No recurring reminders yet", modifier = Modifier.padding(horizontal = 16.dp)) }
            }

            state.sections.forEach { section ->
                item(contentType = "recurring_section_header") {
                    Text(
                        text = section.category,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                items(
                    items = section.reminders,
                    key = { "rec_${it.id}" },
                    contentType = { "recurring_item" }
                ) { reminder ->
                    RecurringReminderRow(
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
}

@Composable
private fun RecurringReminderRow(
    reminder: RecurringReminderItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember(reminder.id) { mutableStateOf(false) }

    ListItem(
        overlineContent = {
            Text(reminder.cadenceBadge)
        },
        headlineContent = { Text(reminder.title) },
        supportingContent = {
            androidx.compose.foundation.layout.Column {
                Text(reminder.nextOccurrenceText)
                reminder.notes?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(note)
                }
            }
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
