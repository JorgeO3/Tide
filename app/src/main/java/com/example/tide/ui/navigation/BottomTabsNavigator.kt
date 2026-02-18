package com.example.tide.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavController

@Composable
fun BottomTabsNavigator(navController: NavController) {
    ExpressiveDockBottomBar(navController = navController)
}