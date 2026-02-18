package com.example.tide.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import com.example.tide.ui.navigation.BottomTabsNavigator
import com.example.tide.ui.navigation.ExpressiveDockFab
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.navigation.dockDestinations
import com.example.tide.ui.screens.*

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
                        scaleIn(
                            initialScale = 0.92f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) + fadeIn(animationSpec = tween(220, delayMillis = 90))
                    },
                    exitTransition = {
                        scaleOut(
                            targetScale = 1.08f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) + fadeOut(animationSpec = tween(220))
                    },
                    popEnterTransition = {
                        scaleIn(
                            initialScale = 1.08f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) + fadeIn(animationSpec = tween(220, delayMillis = 90))
                    },
                    popExitTransition = {
                        scaleOut(
                            targetScale = 0.92f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) + fadeOut(animationSpec = tween(220))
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
                    
                    composable(
                        route = TideRoutes.REMINDER_FORM,
                        arguments = listOf(
                            navArgument("mode") { type = NavType.StringType; defaultValue = "create" },
                            navArgument("reminderId") { type = NavType.StringType; nullable = true; defaultValue = null },
                            navArgument("initialType") { type = NavType.StringType; nullable = true; defaultValue = null }
                        )
                    ) { backStackEntry ->
                        ReminderFormScreen(
                            navController = navController,
                            mode = backStackEntry.arguments?.getString("mode") ?: "create",
                            reminderId = backStackEntry.arguments?.getString("reminderId"),
                            initialType = backStackEntry.arguments?.getString("initialType")
                        )
                    }
                    composable(
                        route = TideRoutes.REMINDER_DETAIL,
                        arguments = listOf(navArgument("reminderId") { type = NavType.StringType })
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
                        .fillMaxWidth()
                        .wrapContentHeight(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // 1. Draw the Navigation Dock first (Bottom layer)
                    BottomTabsNavigator(navController = navController)

                    // 2. Draw the FAB last (Top layer)
                    ExpressiveDockFab { action ->
                        when (action) {
                            "TASK" -> navController.navigate(TideRoutes.reminderForm(initialType = "ONE_SHOT"))
                            "ROUTINE" -> navController.navigate(TideRoutes.reminderForm(initialType = "RECURRING"))
                            "BLUEPRINT" -> navController.navigate(TideRoutes.TEMPLATE_FORM)
                        }
                    }
                }
            }
        }
    }
}
