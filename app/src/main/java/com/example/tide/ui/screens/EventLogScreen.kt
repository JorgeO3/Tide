package com.example.tide.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.ui.viewmodel.EventLogViewModel
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventLogScreen(
    navController: NavController,
    vm: EventLogViewModel = viewModel()
) {
    val events by vm.events.collectAsStateWithLifecycle()
    val formatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss") }
    val zoneId = remember { ZoneId.systemDefault() }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Event Log") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (events.isEmpty()) {
                item {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("No events yet")
                    }
                }
            }

            items(events, key = { "event_${it.id}" }) { event ->
                val timestamp = event.timestamp
                    .atZone(zoneId)
                    .format(formatter)
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "$timestamp · ${event.eventType.name}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "reminder=${event.reminderId ?: "-"} instance=${event.instanceId ?: "-"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!event.metadata.isNullOrBlank()) {
                        Text(text = event.metadata, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
