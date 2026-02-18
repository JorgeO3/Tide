package com.example.tide.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.tide.ui.navigation.BottomTabsNavigator
import com.example.tide.ui.navigation.ExpressiveDockFab
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.navigation.dockDestinations
import com.example.tide.ui.screens.CadencePresetsScreen
import com.example.tide.ui.screens.EventLogScreen
import com.example.tide.ui.screens.ExportImportScreen
import com.example.tide.ui.screens.HomeScreen
import com.example.tide.ui.screens.OneShotScreen
import com.example.tide.ui.screens.ReminderDetailScreen
import com.example.tide.ui.screens.ReminderFormScreen
import com.example.tide.ui.screens.RecurringScreen
import com.example.tide.ui.screens.ReliabilityStatusScreen
import com.example.tide.ui.screens.SettingsScreen
import com.example.tide.ui.screens.TemplatesScreen

@Composable
fun TideApp(
    openReminderId: String?,
    onOpenReminderHandled: () -> Unit,
    onRouteChanged: (String?) -> Unit = {}
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = dockDestinations.any { destination ->
        currentRoute?.startsWith(destination.route) == true
    }

    LaunchedEffect(openReminderId) {
        if (openReminderId.isNullOrBlank()) return@LaunchedEffect
        navController.navigate(TideRoutes.reminderDetail(openReminderId))
        onOpenReminderHandled()
    }

    LaunchedEffect(currentRoute) {
        onRouteChanged(currentRoute)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBottomBar) {
                    BottomTabsNavigator(navController = navController)
                }
            },
            floatingActionButton = {
                if (showBottomBar) {
                    ExpressiveDockFab {
                        navController.navigate(
                            TideRoutes.reminderForm(mode = "create", reminderId = null)
                        )
                    }
                }
            },
            floatingActionButtonPosition = FabPosition.Center
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = TideRoutes.HOME,
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
            ) {
                composable(TideRoutes.HOME) { HomeScreen(navController) }
                composable(TideRoutes.ONE_SHOT) { OneShotScreen(navController) }
                composable(TideRoutes.RECURRING) { RecurringScreen(navController) }
                composable(TideRoutes.TEMPLATES) { TemplatesScreen(navController) }
                composable(TideRoutes.SETTINGS) { SettingsScreen(navController) }
                composable(TideRoutes.RELIABILITY_STATUS) { ReliabilityStatusScreen(navController) }
                composable(TideRoutes.CADENCE_PRESETS) { CadencePresetsScreen(navController) }
                composable(TideRoutes.EXPORT_IMPORT) { ExportImportScreen(navController) }
                composable(TideRoutes.EVENT_LOG) { EventLogScreen(navController) }
                composable(
                    route = TideRoutes.REMINDER_FORM,
                    arguments = listOf(
                        navArgument("mode") {
                            type = NavType.StringType
                            defaultValue = "create"
                        },
                        navArgument("reminderId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { backStackEntry ->
                    ReminderFormScreen(
                        navController = navController,
                        mode = backStackEntry.arguments?.getString("mode") ?: "create",
                        reminderId = backStackEntry.arguments?.getString("reminderId")
                    )
                }
                composable(
                    route = TideRoutes.REMINDER_DETAIL,
                    arguments = listOf(
                        navArgument("reminderId") {
                            type = NavType.StringType
                        }
                    )
                ) { backStackEntry ->
                    ReminderDetailScreen(
                        navController = navController,
                        reminderId = backStackEntry.arguments?.getString("reminderId").orEmpty()
                    )
                }
            }
        }
    }
}
