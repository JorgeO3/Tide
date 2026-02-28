package com.example.tide.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.tide.R
import com.example.tide.settings.AppSettings
import com.example.tide.settings.dataStore
import com.example.tide.ui.theme.TideTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class TideWidgetConfigureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }

        val globalDefaults = runBlocking {
            val appSettings = AppSettings(applicationContext.dataStore)
            TideWidgetConfig(
                maxItems = appSettings.widgetMaxItems.first(),
                showDoneAction = appSettings.widgetShowDoneAction.first(),
                showSnoozeAction = appSettings.widgetShowSnoozeAction.first(),
                title = "",
                categoryFilter = "",
                importantOnly = false,
                showRelativeTime = true
            )
        }
        val currentConfig = TideWidgetPreferences.read(
            context = this,
            appWidgetId = appWidgetId,
            fallback = globalDefaults
        )

        setResult(RESULT_CANCELED)
        setContent {
            TideTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var maxItemsText by remember { mutableStateOf(currentConfig.maxItems.toString()) }
                    var showDone by remember { mutableStateOf(currentConfig.showDoneAction) }
                    var showSnooze by remember { mutableStateOf(currentConfig.showSnoozeAction) }
                    var titleText by remember { mutableStateOf(currentConfig.title) }
                    var categoryFilterText by remember { mutableStateOf(currentConfig.categoryFilter) }
                    var importantOnly by remember { mutableStateOf(currentConfig.importantOnly) }
                    var showRelativeTime by remember { mutableStateOf(currentConfig.showRelativeTime) }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.widget_config_title),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = stringResource(R.string.widget_config_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = maxItemsText,
                            onValueChange = { maxItemsText = it.filter { ch -> ch.isDigit() } },
                            label = { Text(stringResource(R.string.settings_widget_max_items_label)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium
                        )
                        OutlinedTextField(
                            value = titleText,
                            onValueChange = { titleText = it },
                            label = { Text(stringResource(R.string.widget_config_title_label)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium
                        )
                        OutlinedTextField(
                            value = categoryFilterText,
                            onValueChange = { categoryFilterText = it },
                            label = { Text(stringResource(R.string.widget_config_category_filter)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = showDone,
                                onClick = { showDone = !showDone },
                                label = { Text(stringResource(R.string.action_done)) }
                            )
                            FilterChip(
                                selected = showSnooze,
                                onClick = { showSnooze = !showSnooze },
                                label = { Text(stringResource(R.string.action_snooze)) }
                            )
                            FilterChip(
                                selected = importantOnly,
                                onClick = { importantOnly = !importantOnly },
                                label = { Text(stringResource(R.string.widget_config_important_only)) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.widget_config_done_switch),
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = showDone,
                                onCheckedChange = { showDone = it }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.widget_config_snooze_switch),
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = showSnooze,
                                onCheckedChange = { showSnooze = it }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.widget_config_show_relative_time),
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = showRelativeTime,
                                onCheckedChange = { showRelativeTime = it }
                            )
                        }
                        Button(
                            onClick = {
                                val maxItems = maxItemsText.toIntOrNull()?.coerceIn(1, 8) ?: globalDefaults.maxItems
                                TideWidgetPreferences.write(
                                    context = this@TideWidgetConfigureActivity,
                                    appWidgetId = appWidgetId,
                                    config = TideWidgetConfig(
                                        maxItems = maxItems,
                                        showDoneAction = showDone,
                                        showSnoozeAction = showSnooze,
                                        title = titleText.trim(),
                                        categoryFilter = categoryFilterText.trim(),
                                        importantOnly = importantOnly,
                                        showRelativeTime = showRelativeTime
                                    )
                                )
                                sendBroadcast(
                                    Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                                        component = ComponentName(
                                            this@TideWidgetConfigureActivity,
                                            TideWidgetReceiver::class.java
                                        )
                                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(appWidgetId))
                                    }
                                )
                                setResult(
                                    RESULT_OK,
                                    Intent().apply {
                                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                    }
                                )
                                finish()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Text(stringResource(R.string.action_apply))
                        }
                    }
                }
            }
        }
    }
}
