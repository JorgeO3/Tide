package com.example.tide

import android.os.Bundle
import android.util.Log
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
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.example.tide.data.TideDatabase
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.data.seed.DefaultDataSeeder
import com.example.tide.scheduler.TideNotificationManager
import com.example.tide.scheduler.TideScheduler
import com.example.tide.scheduler.workers.FullRebuildWorker
import com.example.tide.ui.TideApp
import com.example.tide.ui.theme.TideTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var openReminderId by mutableStateOf<String?>(null)
    private var jankStats: JankStats? = null
    private var metricsStateHolder: PerformanceMetricsState.Holder? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openReminderId = intent?.getStringExtra(EXTRA_OPEN_REMINDER_ID)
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
            TideTheme {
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

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openReminderId = intent.getStringExtra(EXTRA_OPEN_REMINDER_ID)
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

    private fun shouldEnqueueFullRebuild(lastFullRebuild: Long): Boolean {
        if (lastFullRebuild == 0L) return true
        val elapsed = System.currentTimeMillis() - lastFullRebuild
        return elapsed >= FULL_REBUILD_MIN_INTERVAL_MS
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
