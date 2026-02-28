package com.example.tide.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.R
import com.example.tide.ui.theme.categoryContainerColor
import com.example.tide.ui.theme.categoryOnContainerColor
import com.example.tide.ui.theme.spacing
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.viewmodel.OneShotViewModel
import com.example.tide.ui.viewmodel.RecurringViewModel
import com.example.tide.ui.viewmodel.OneShotFilter

private enum class RemindersTab(val titleRes: Int) {
    TASKS(R.string.nav_schedule), // Using Schedule for the tab too or keep Tasks? User didn't specify tab names.
    // Let's use simple tab names
}

// Actually, let's stick to the screen titles.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    navController: NavController,
    oneShotVm: OneShotViewModel = viewModel(),
    recurringVm: RecurringViewModel = viewModel()
) {
    val oneShotState by oneShotVm.uiState.collectAsStateWithLifecycle()
    val recurringState by recurringVm.uiState.collectAsStateWithLifecycle()
    
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    
    var reminderToDelete by remember { mutableStateOf<Pair<String, String>?>(null) } // ID to Title

    LaunchedEffect(oneShotVm) {
        oneShotVm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(selectedTabIndex) {
        if (selectedTabIndex == 1) {
            recurringVm.activate()
        }
    }

    if (reminderToDelete != null) {
        AlertDialog(
            onDismissRequest = { reminderToDelete = null },
            title = { Text(stringResource(R.string.action_remove) + "?") },
            text = { Text("Are you sure you want to remove '${reminderToDelete?.second}'? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        reminderToDelete?.let { 
                            if (selectedTabIndex == 0) oneShotVm.deleteReminder(it.first, it.second)
                            else recurringVm.deleteReminder(it.first, it.second)
                        }
                        reminderToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.action_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { reminderToDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    Scaffold(
        topBar = {
            RemindersTopBar()
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SecondaryTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary,
                divider = {}
            ) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    text = {
                        Text(
                            text = stringResource(R.string.tab_tasks),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    text = {
                        Text(
                            text = stringResource(R.string.tab_routines),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 100.dp, top = MaterialTheme.spacing.small),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
            ) {
                item {
                    val query = if (selectedTabIndex == 0) oneShotState.searchQuery else recurringState.searchQuery
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            if (selectedTabIndex == 0) {
                                oneShotVm.updateSearchQuery(it)
                            } else {
                                recurringVm.updateSearchQuery(it)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaterialTheme.spacing.screenPadding),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        label = { Text(stringResource(R.string.label_search)) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) }
                    )
                }
                if (selectedTabIndex == 0) {
                    item {
                        TaskFilters(
                            selected = oneShotState.selectedFilter,
                            onSelect = oneShotVm::setFilter
                        )
                    }
                    item {
                        TagFilters(
                            selected = oneShotState.selectedTag,
                            tags = oneShotState.availableTags,
                            onSelect = oneShotVm::setTagFilter
                        )
                    }

                    if (oneShotState.reminders.isEmpty()) {
                        item { EmptyState(stringResource(R.string.empty_schedule)) }
                    }

                    items(
                        items = oneShotState.reminders,
                        key = { "task_${it.id}" },
                        contentType = { "task" }
                    ) { item ->
                        UnifiedReminderCard(
                            title = item.title,
                            subtitle = item.dueText,
                            category = "Task",
                            icon = Icons.AutoMirrored.Rounded.Assignment,
                            onClick = { navController.navigate(TideRoutes.reminderDetail(item.id)) },
                            onEdit = { navController.navigate(TideRoutes.reminderForm("edit", item.id)) },
                            onDelete = { reminderToDelete = item.id to item.title },
                            tags = item.tags
                        )
                    }
                } else {
                    item {
                        TagFilters(
                            selected = recurringState.selectedTag,
                            tags = recurringState.availableTags,
                            onSelect = recurringVm::setTagFilter
                        )
                    }

                    if (recurringState.sections.isEmpty()) {
                        item { EmptyState(stringResource(R.string.empty_schedule)) }
                    }

                    recurringState.sections.forEach { section ->
                        item { SectionLabel(section.category) }
                        items(
                            items = section.reminders,
                            key = { "routine_${it.id}" },
                            contentType = { "routine" }
                        ) { item ->
                            UnifiedReminderCard(
                                title = item.title,
                                subtitle = item.nextOccurrenceText,
                                category = item.cadenceBadge,
                                icon = Icons.Rounded.Repeat,
                                onClick = { navController.navigate(TideRoutes.reminderDetail(item.id)) },
                                onEdit = { navController.navigate(TideRoutes.reminderForm("edit", item.id)) },
                                onDelete = { reminderToDelete = item.id to item.title },
                                tags = item.tags
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemindersTopBar() {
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
            text = stringResource(R.string.screen_schedule_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.screen_schedule_subtitle),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun TaskFilters(selected: OneShotFilter, onSelect: (OneShotFilter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.screenPadding, vertical = MaterialTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
        OneShotFilter.entries.forEach { filter ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = { Text(filter.name.lowercase().replaceFirstChar { it.uppercase() }) },
                shape = MaterialTheme.shapes.small
            )
        }
    }
}

@Composable
private fun TagFilters(
    selected: String?,
    tags: List<String>,
    onSelect: (String?) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        contentPadding = PaddingValues(vertical = MaterialTheme.spacing.extraSmall)
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.filter_all_tags)) },
                shape = MaterialTheme.shapes.small
            )
        }
        items(tags.take(6), key = { it }) { tag ->
            FilterChip(
                selected = selected == tag,
                onClick = { onSelect(if (selected == tag) null else tag) },
                label = { Text("#$tag") },
                shape = MaterialTheme.shapes.small
            )
        }
    }
}

@Composable
private fun UnifiedReminderCard(
    title: String,
    subtitle: String,
    category: String,
    icon: ImageVector,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    tags: List<String> = emptyList()
) {
    var showMenu by remember { mutableStateOf(false) }
    val categoryContainer = categoryContainerColor(category)
    val categoryOnContainer = categoryOnContainerColor(category)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.extraSmall)
            .clickable { onClick() },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(MaterialTheme.spacing.large),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                    Surface(
                        color = categoryContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = category.uppercase(),
                            modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.tiny),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = categoryOnContainer
                        )
                    }
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (tags.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
                        tags.take(2).forEach { tag ->
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Rounded.MoreVert, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_edit)) },
                        onClick = { showMenu = false; onEdit() },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_remove), color = MaterialTheme.colorScheme.error) },
                        onClick = { showMenu = false; onDelete() },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.screenPadding, vertical = MaterialTheme.spacing.small),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun EmptyState(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(MaterialTheme.spacing.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large)
    ) {
        Icon(Icons.Rounded.Inbox, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.surfaceVariant)
        Text(message, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
