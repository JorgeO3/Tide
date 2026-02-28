package com.example.tide.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.example.tide.ui.navigation.BottomTabsNavigator
import com.example.tide.ui.navigation.ExpressiveDockFab
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.navigation.dockDestinations
import com.example.tide.ui.screens.*
import androidx.compose.animation.core.CubicBezierEasing
import kotlinx.coroutines.CancellationException

private val EmphasizedEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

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
        currentRoute == destination.route
    }

    LaunchedEffect(openReminderId) {
        if (openReminderId.isNullOrBlank()) return@LaunchedEffect
        navController.navigate(TideRoutes.reminderDetail(openReminderId))
        onOpenReminderHandled()
    }

    LaunchedEffect(currentRoute) {
        onRouteChanged(currentRoute)
    }

    PredictiveBackHandler(enabled = navController.previousBackStackEntry != null) { progress ->
        try {
            progress.collect { /* Progress is handled by system back animation */ }
            navController.popBackStack()
        } catch (_: CancellationException) {
            // Gesture cancelled by the user; keep current destination.
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { padding ->
                NavHost(
                    navController = navController,
                    startDestination = TideRoutes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .consumeWindowInsets(padding),
                    enterTransition = {
                        slideInHorizontally(
                            initialOffsetX = { it / 8 },
                            animationSpec = tween(400, easing = EmphasizedEasing)
                        ) + fadeIn(
                            animationSpec = tween(400, easing = EmphasizedEasing)
                        ) + scaleIn(
                            initialScale = 0.96f,
                            animationSpec = tween(400, easing = EmphasizedEasing)
                        )
                    },
                    exitTransition = {
                        slideOutHorizontally(
                            targetOffsetX = { -it / 8 },
                            animationSpec = tween(400, easing = EmphasizedEasing)
                        ) + fadeOut(
                            animationSpec = tween(200, easing = EmphasizedEasing)
                        ) + scaleOut(
                            targetScale = 0.96f,
                            animationSpec = tween(400, easing = EmphasizedEasing)
                        )
                    },
                    popEnterTransition = {
                        slideInHorizontally(
                            initialOffsetX = { -it / 8 },
                            animationSpec = tween(400, easing = EmphasizedEasing)
                        ) + fadeIn(
                            animationSpec = tween(400, easing = EmphasizedEasing)
                        ) + scaleIn(
                            initialScale = 0.96f,
                            animationSpec = tween(400, easing = EmphasizedEasing)
                        )
                    },
                    popExitTransition = {
                        slideOutHorizontally(
                            targetOffsetX = { it / 8 },
                            animationSpec = tween(400, easing = EmphasizedEasing)
                        ) + fadeOut(
                            animationSpec = tween(200, easing = EmphasizedEasing)
                        ) + scaleOut(
                            targetScale = 0.96f,
                            animationSpec = tween(400, easing = EmphasizedEasing)
                        )
                    }
                ) {
                    composable(TideRoutes.HOME) { HomeScreen(navController) }
                    composable(TideRoutes.REMINDERS) { RemindersScreen(navController) }
                    composable(TideRoutes.TEMPLATES) { TemplatesScreen(navController) }
                    composable(TideRoutes.SETTINGS) { SettingsScreen(navController) }
                    composable(
                        route = TideRoutes.TEMPLATE_FORM,
                        arguments = listOf(
                            navArgument("templateId") { type = NavType.StringType; nullable = true; defaultValue = null }
                        )
                    ) { backStackEntry ->
                        TemplateFormScreen(
                            navController = navController,
                            templateId = backStackEntry.arguments?.getString("templateId")
                        )
                    }
                    
                    composable(TideRoutes.RELIABILITY_STATUS) { ReliabilityStatusScreen(navController) }
                    composable(TideRoutes.CADENCE_PRESETS) { CadencePresetsScreen(navController) }
                    composable(TideRoutes.EXPORT_IMPORT) { ExportImportScreen(navController) }
                    composable(TideRoutes.EVENT_LOG) { EventLogScreen(navController) }
                    composable(TideRoutes.HABITS_DASHBOARD) { HabitsDashboardScreen(navController) }
                    composable(TideRoutes.CALENDAR) { CalendarScreen(navController) }
                    
                    composable(
                        route = TideRoutes.REMINDER_FORM,
                        arguments = listOf(
                            navArgument("mode") { type = NavType.StringType; defaultValue = "create" },
                            navArgument("reminderId") { type = NavType.StringType; nullable = true; defaultValue = null },
                            navArgument("initialType") { type = NavType.StringType; nullable = true; defaultValue = null },
                            navArgument("templateId") { type = NavType.StringType; nullable = true; defaultValue = null }
                        )
                    ) { backStackEntry ->
                        ReminderFormScreen(
                            navController = navController,
                            mode = backStackEntry.arguments?.getString("mode") ?: "create",
                            reminderId = backStackEntry.arguments?.getString("reminderId"),
                            initialType = backStackEntry.arguments?.getString("initialType"),
                            templateId = backStackEntry.arguments?.getString("templateId")
                        )
                    }
                    composable(
                        route = TideRoutes.REMINDER_DETAIL,
                        arguments = listOf(navArgument("reminderId") { type = NavType.StringType }),
                        deepLinks = listOf(
                            navDeepLink {
                                uriPattern = TideRoutes.REMINDER_DETAIL_DEEP_LINK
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

            if (showBottomBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // Layer 0: The Dock
                    BottomTabsNavigator(navController = navController)

                    // Layer 1: The FAB (aligned using its internal offset logic)
                    ExpressiveDockFab { action ->
                        when (action) {
                            "TASK" -> navController.navigate(TideRoutes.reminderForm(initialType = "ONE_SHOT"))
                            "ROUTINE" -> navController.navigate(TideRoutes.reminderForm(initialType = "RECURRING"))
                            "BLUEPRINT" -> navController.navigate(TideRoutes.templateForm())
                        }
                    }
                }
            }
        }
    }
}
