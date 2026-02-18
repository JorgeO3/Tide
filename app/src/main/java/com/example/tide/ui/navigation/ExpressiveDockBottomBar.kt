package com.example.tide.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.tide.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

internal object TideDockTokens {
    val barHeight = 80.dp 
    val barCornerRadius = 32.dp
    const val BAR_BACKGROUND_ALPHA = 1.00f
    val barBorderWidth = 1.2.dp
    const val BAR_BORDER_ALPHA = 0.15f
    val barShadowElevation = 8.dp
    val barTonalElevation = 4.dp
    val barHorizontalInset = 16.dp
    val barTopInset = 2.dp
    val barBottomInset = 8.dp
    val contentHorizontalPadding = 12.dp

    val indicatorHeight = 40.dp
    val indicatorCornerRadius = 20.dp
    val indicatorTopPadding = 12.dp
    val indicatorBaseWidth = 64.dp
    val indicatorStretchWidth = 84.dp
    val indicatorOvershootDistance = 10.dp
    const val indicatorStretchDurationMillis = 150
    const val indicatorSlideDurationMillis = 280
    const val indicatorSettleDurationMillis = 200

    val fabWrapperSize = 72.dp
    val fabWrapperCornerRadius = 32.dp
    val fabSize = 60.dp // Balanced size
    val fabCornerRadius = 20.dp // Clean squircle
    val fabVerticalOffset = 84.dp

    val navItemMinSize = 44.dp
    val navIconSize = 24.dp
    val navSelectedIconTranslateY = (-1).dp
}

val dockDestinations = listOf(
    TopLevelDestination(TideRoutes.HOME, R.string.home_title, Icons.Filled.Home),
    TopLevelDestination(TideRoutes.ONE_SHOT, R.string.one_shot_title, Icons.Filled.ElectricBolt),
    TopLevelDestination(TideRoutes.RECURRING, R.string.recurring_title, Icons.Filled.Cached),
    TopLevelDestination(TideRoutes.SETTINGS, R.string.settings_title, Icons.Filled.Settings)
)

@Composable
fun ExpressiveDockBottomBar(navController: NavController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val routeSelectedIndex = remember(currentRoute) {
        dockDestinations.indexOfFirst { currentRoute?.startsWith(it.route) == true }
            .takeIf { it >= 0 }
    }
    var selectedIndex by rememberSaveable {
        mutableIntStateOf(routeSelectedIndex ?: 0)
    }
    var pendingNavigationTarget by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(routeSelectedIndex) {
        if (routeSelectedIndex != null && pendingNavigationTarget == routeSelectedIndex) {
            pendingNavigationTarget = null
        }
        if (routeSelectedIndex != null && selectedIndex != routeSelectedIndex) {
            selectedIndex = routeSelectedIndex
        }
    }

    val density = LocalDensity.current
    val baseWidthPx = with(density) { TideDockTokens.indicatorBaseWidth.toPx() }
    val stretchWidthPx = with(density) { TideDockTokens.indicatorStretchWidth.toPx() }
    val overshootPx = with(density) { TideDockTokens.indicatorOvershootDistance.toPx() }
    val indicatorTopPx = with(density) { TideDockTokens.indicatorTopPadding.roundToPx() }

    val indicatorLeftPx = remember { Animatable(0f) }
    val indicatorWidthPx = remember { Animatable(baseWidthPx) }
    var indicatorReady by remember { mutableStateOf(false) }

    LaunchedEffect(baseWidthPx) {
        indicatorWidthPx.snapTo(baseWidthPx)
    }

    // Main Container with navigation padding to lift the floating bar
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = TideDockTokens.barHorizontalInset,
                end = TideDockTokens.barHorizontalInset,
                top = TideDockTokens.barTopInset,
                bottom = TideDockTokens.barBottomInset
            )
    ) {
        DockBarSurface {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = TideDockTokens.contentHorizontalPadding)
            ) {
                val contentWidthPx = with(density) { maxWidth.toPx() }
                val spacerPx = with(density) { TideDockTokens.fabWrapperSize.toPx() }
                val selectedCenterPx = remember(selectedIndex, contentWidthPx, spacerPx) {
                    dockItemCenterPx(
                        selectedIndex = selectedIndex,
                        contentWidthPx = contentWidthPx,
                        spacerPx = spacerPx
                    )
                }

                LaunchedEffect(
                    selectedIndex,
                    selectedCenterPx,
                    baseWidthPx,
                    stretchWidthPx,
                    overshootPx
                ) {
                    val centerPx = selectedCenterPx ?: return@LaunchedEffect
                    val targetBaseLeft = centerPx - (baseWidthPx / 2f)
                    if (!indicatorReady) {
                        indicatorLeftPx.snapTo(targetBaseLeft)
                        indicatorWidthPx.snapTo(baseWidthPx)
                        indicatorReady = true
                        return@LaunchedEffect
                    }

                    if (pendingNavigationTarget != selectedIndex && routeSelectedIndex == selectedIndex) {
                        if (abs(indicatorLeftPx.value - targetBaseLeft) > 0.5f) {
                            indicatorLeftPx.animateTo(targetBaseLeft, spring(stiffness = Spring.StiffnessLow))
                        }
                        if (abs(indicatorWidthPx.value - baseWidthPx) > 0.5f) {
                            indicatorWidthPx.animateTo(baseWidthPx, spring(stiffness = Spring.StiffnessLow))
                        }
                        return@LaunchedEffect
                    }

                    val movingRight = targetBaseLeft > indicatorLeftPx.value
                    val direction = if (movingRight) 1f else -1f
                    val overshootLeft = targetBaseLeft + (direction * overshootPx)
                    coroutineScope {
                        launch {
                            indicatorWidthPx.animateTo(
                                targetValue = stretchWidthPx,
                                animationSpec = tween(durationMillis = TideDockTokens.indicatorStretchDurationMillis)
                            )
                            indicatorWidthPx.animateTo(
                                targetValue = baseWidthPx,
                                animationSpec = tween(durationMillis = TideDockTokens.indicatorSettleDurationMillis)
                            )
                        }
                        launch {
                            indicatorLeftPx.animateTo(
                                targetValue = overshootLeft,
                                animationSpec = tween(durationMillis = TideDockTokens.indicatorSlideDurationMillis)
                            )
                            indicatorLeftPx.animateTo(
                                targetValue = targetBaseLeft,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    }

                    if (pendingNavigationTarget == selectedIndex && routeSelectedIndex != selectedIndex) {
                        pendingNavigationTarget = null
                        navController.navigate(dockDestinations[selectedIndex].route) {
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }

                ActiveIndicator(
                    visible = indicatorReady,
                    topOffsetPx = indicatorTopPx,
                    leftPx = indicatorLeftPx.value,
                    widthPx = indicatorWidthPx.value
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.Center
                ) {
                    dockDestinations.forEachIndexed { index, destination ->
                        if (index == 2) {
                            Spacer(modifier = Modifier.width(TideDockTokens.fabWrapperSize))
                        }

                        DockNavItem(
                            modifier = Modifier.weight(1f),
                            destination = destination,
                            isSelected = selectedIndex == index,
                            onClick = {
                                if (selectedIndex != index) {
                                    selectedIndex = index
                                    if (routeSelectedIndex != index) {
                                        pendingNavigationTarget = index
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockBarSurface(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(TideDockTokens.barHeight),
        shape = RoundedCornerShape(TideDockTokens.barCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = TideDockTokens.barTonalElevation,
        shadowElevation = TideDockTokens.barShadowElevation,
        border = BorderStroke(
            width = TideDockTokens.barBorderWidth,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
        )
    ) {
        content()
    }
}

@Composable
private fun ActiveIndicator(
    visible: Boolean,
    topOffsetPx: Int,
    leftPx: Float,
    widthPx: Float
) {
    if (!visible) return

    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(0f)
    ) {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = leftPx.roundToInt(),
                        y = topOffsetPx
                    )
                }
                .width(with(density) { max(widthPx, 1f).toDp() })
                .height(TideDockTokens.indicatorHeight)
                .clip(RoundedCornerShape(TideDockTokens.indicatorCornerRadius))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
        )
    }
}

@Composable
private fun DockNavItem(
    modifier: Modifier = Modifier,
    destination: TopLevelDestination,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val label = stringResource(destination.labelRes)
    val icon = dockIconFor(
        route = destination.route,
        isSelected = isSelected
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = TideDockTokens.indicatorTopPadding)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Box(
            modifier = Modifier.height(TideDockTokens.indicatorHeight),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier
                    .size(TideDockTokens.navIconSize)
                    .offset(y = if (isSelected) TideDockTokens.navSelectedIconTranslateY else 0.dp),
                tint = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                }
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (isSelected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            }
        )
    }
}

private fun dockItemCenterPx(
    selectedIndex: Int,
    contentWidthPx: Float,
    spacerPx: Float
): Float? {
    val itemCount = dockDestinations.size
    if (itemCount <= 0) return null
    val itemsWidth = contentWidthPx - spacerPx
    if (itemsWidth <= 0f) return null
    val slotWidth = itemsWidth / itemCount.toFloat()

    var start = 0f
    repeat(itemCount) { index ->
        if (index == 2) {
            start += spacerPx
        }
        val center = start + (slotWidth / 2f)
        if (index == selectedIndex) {
            return center
        }
        start += slotWidth
    }
    return null
}

private fun dockIconFor(route: String, isSelected: Boolean): ImageVector {
    return when (route) {
        TideRoutes.HOME -> if (isSelected) Icons.Filled.Home else Icons.Outlined.Home
        TideRoutes.ONE_SHOT -> if (isSelected) Icons.Filled.ElectricBolt else Icons.Outlined.ElectricBolt
        TideRoutes.RECURRING -> if (isSelected) Icons.Filled.Cached else Icons.Outlined.Cached
        TideRoutes.SETTINGS -> if (isSelected) Icons.Filled.Settings else Icons.Outlined.Settings
        else -> if (isSelected) Icons.Filled.Home else Icons.Outlined.Home
    }
}