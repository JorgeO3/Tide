package com.example.tide

import android.os.Bundle
import android.util.Log
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.lifecycleScope
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.example.tide.data.TideDatabase
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.data.seed.DefaultDataSeeder
import com.example.tide.scheduler.TideNotificationManager
import com.example.tide.scheduler.TideScheduler
import com.example.tide.scheduler.workers.FullRebuildWorker
import com.example.tide.settings.AppLanguage
import com.example.tide.settings.CategoryColorStyle
import com.example.tide.settings.ThemeMode
import com.example.tide.ui.TideApp
import com.example.tide.ui.theme.TideTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var openReminderId by mutableStateOf<String?>(null)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var useDynamicColor by mutableStateOf(true)
    private var categoryColorStyle by mutableStateOf(CategoryColorStyle.EXPRESSIVE)
    private var categoryColorOverrides by mutableStateOf("")
    private var appLanguage by mutableStateOf(AppLanguage.ENGLISH)
    private var jankStats: JankStats? = null
    private var metricsStateHolder: PerformanceMetricsState.Holder? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openReminderId = extractOpenReminderId(intent)
        metricsStateHolder = PerformanceMetricsState.getHolderForHierarchy(window.decorView)
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            jankStats = JankStats.createAndTrack(window) { frameData ->
                if (frameData.isJank) {
                    Log.d(TAG, "Jank frame detected: $frameData")
                }
            }
        }

        // Initialize notification channels
        TideNotificationManager(this).createNotificationChannels()

        lifecycleScope.launch {
            val settingsRepository = TideServiceLocator.settingsRepository(this@MainActivity)
            combine(
                settingsRepository.themeMode,
                settingsRepository.useDynamicColor,
                settingsRepository.categoryColorStyle,
                settingsRepository.categoryColorOverrides,
                settingsRepository.appLanguage
            ) { mode, dynamicColor, style, overrides, language ->
                Quintuple(mode, dynamicColor, style, overrides, language)
            }.collect { (mode, dynamicColor, style, overrides, language) ->
                themeMode = mode
                useDynamicColor = dynamicColor
                categoryColorStyle = style
                categoryColorOverrides = overrides
                if (appLanguage != language) {
                    appLanguage = language
                    applyLanguage(language)
                }
            }
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val settingsRepository = TideServiceLocator.settingsRepository(this@MainActivity)
            TideServiceLocator.reliabilityRepository(this@MainActivity).refreshPersistentReliabilityState()
            val database = TideDatabase.getInstance(this@MainActivity)
            DefaultDataSeeder.seedIfNeeded(database)
            TideScheduler(this@MainActivity).scheduleAuditorWork()
            val lastFullRebuild = settingsRepository.lastFullRebuild.first()
            if (shouldEnqueueFullRebuild(lastFullRebuild)) {
                WorkManager.getInstance(this@MainActivity).enqueueUniqueWork(
                    "tide_full_rebuild_on_launch",
                    ExistingWorkPolicy.KEEP,
                    FullRebuildWorker.createRequest()
                )
            }
        }

        setContent {
            TideTheme(
                themeMode = themeMode,
                useDynamicColor = useDynamicColor,
                categoryColorStyle = categoryColorStyle,
                categoryColorOverrides = categoryColorOverrides
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TideApp(
                        openReminderId = openReminderId,
                        onOpenReminderHandled = { openReminderId = null },
                        onRouteChanged = ::updatePerformanceRouteState
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openReminderId = extractOpenReminderId(intent)
    }

    override fun onDestroy() {
        jankStats?.isTrackingEnabled = false
        jankStats = null
        metricsStateHolder = null
        super.onDestroy()
    }

    private fun updatePerformanceRouteState(route: String?) {
        metricsStateHolder?.state?.putState("route", route ?: "none")
    }

    companion object {
        const val EXTRA_OPEN_REMINDER_ID = "extra_open_reminder_id"
        private const val FULL_REBUILD_MIN_INTERVAL_MS = 24L * 60L * 60L * 1000L
        private const val TAG = "TideJank"
    }

    private data class Quintuple<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )

    private fun shouldEnqueueFullRebuild(lastFullRebuild: Long): Boolean {
        if (lastFullRebuild == 0L) return true
        val elapsed = System.currentTimeMillis() - lastFullRebuild
        return elapsed >= FULL_REBUILD_MIN_INTERVAL_MS
    }

    private fun extractOpenReminderId(intent: Intent?): String? {
        val extraReminderId = intent?.getStringExtra(EXTRA_OPEN_REMINDER_ID)
        if (!extraReminderId.isNullOrBlank()) {
            return extraReminderId
        }

        val data = intent?.data ?: return null
        if (!data.scheme.equals("tide", ignoreCase = true)) {
            return null
        }

        data.getQueryParameter("reminderId")
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }

        if (data.host.equals("reminder", ignoreCase = true)) {
            return data.lastPathSegment?.takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun applyLanguage(language: AppLanguage) {
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(language.languageTag)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun AppPreview() {
    TideTheme {
        TideApp(
            openReminderId = null,
            onOpenReminderHandled = {}
        )
    }
}
