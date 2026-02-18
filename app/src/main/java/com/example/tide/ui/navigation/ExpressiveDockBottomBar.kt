package com.example.tide.ui.navigation

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

internal object TideDockTokens {
    val barHeight = 84.dp
    val barCornerRadius = 36.dp
    val barBorderWidth = 1.dp
    val barShadowElevation = 12.dp
    val barTonalElevation = 8.dp
    val barHorizontalInset = 16.dp
    val barBottomInset = 12.dp
    val contentHorizontalPadding = 16.dp

    val indicatorHeight = 44.dp
    val indicatorCornerRadius = 22.dp
    val indicatorTopPadding = 10.dp
    val indicatorBaseWidth = 68.dp
    val indicatorStretchWidth = 92.dp
    val indicatorOvershootDistance = 12.dp
    
    const val indicatorStretchDurationMillis = 180
    const val indicatorSlideDurationMillis = 320
    const val indicatorSettleDurationMillis = 250

    val fabWrapperSize = 76.dp
    val fabSize = 64.dp
    val fabCornerRadius = 24.dp

    val navIconSize = 24.dp
    val navSelectedIconTranslateY = (-2).dp
}

/**
 * Creates a Superellipse (Squircle) shape for a more organic look.
 */
fun SuperellipseShape(cornerRadius: Float = 0.5f): GenericShape = GenericShape { size, _ ->
    val width = size.width
    val height = size.height
    val r = cornerRadius.coerceIn(0f, 1f) * (max(width, height) / 2f)
    
    // Simple approximation of a superellipse/squircle
    moveTo(r, 0f)
    lineTo(width - r, 0f)
    cubicTo(width - r / 2f, 0f, width, r / 2f, width, r)
    lineTo(width, height - r)
    cubicTo(width, height - r / 2f, width - r / 2f, height, width - r, height)
    lineTo(r, height)
    cubicTo(r / 2f, height, 0f, height - r / 2f, 0f, height - r)
    lineTo(0f, r)
    cubicTo(0f, r / 2f, r / 2f, 0f, r, 0f)
}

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

    LaunchedEffect(routeSelectedIndex) {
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
        if (!indicatorReady) {
            indicatorWidthPx.snapTo(baseWidthPx)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = TideDockTokens.barHorizontalInset,
                end = TideDockTokens.barHorizontalInset,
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

                LaunchedEffect(selectedIndex, selectedCenterPx, baseWidthPx, stretchWidthPx, overshootPx) {
                    val centerPx = selectedCenterPx ?: return@LaunchedEffect
                    val targetBaseLeft = centerPx - (baseWidthPx / 2f)
                    
                    if (!indicatorReady) {
                        indicatorLeftPx.snapTo(targetBaseLeft)
                        indicatorWidthPx.snapTo(baseWidthPx)
                        indicatorReady = true
                        return@LaunchedEffect
                    }

                    val movingRight = targetBaseLeft > indicatorLeftPx.value
                    val direction = if (movingRight) 1f else -1f
                    val overshootLeft = targetBaseLeft + (direction * overshootPx)

                    coroutineScope {
                        launch {
                            // Elastic width animation (Squash and Stretch)
                            indicatorWidthPx.animateTo(
                                targetValue = stretchWidthPx,
                                animationSpec = tween(
                                    durationMillis = TideDockTokens.indicatorStretchDurationMillis,
                                    easing = FastOutSlowInEasing
                                )
                            )
                            indicatorWidthPx.animateTo(
                                targetValue = baseWidthPx,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            )
                        }
                        launch {
                            // Sliding animation with overshoot
                            indicatorLeftPx.animateTo(
                                targetValue = overshootLeft,
                                animationSpec = tween(
                                    durationMillis = TideDockTokens.indicatorSlideDurationMillis,
                                    easing = LinearOutSlowInEasing
                                )
                            )
                            indicatorLeftPx.animateTo(
                                targetValue = targetBaseLeft,
                                animationSpec = spring(
                                    dampingRatio = 0.8f,
                                    stiffness = 400f
                                )
                            )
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
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.startDestinationId) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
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
            .height(TideDockTokens.barHeight)
            .graphicsLayer {
                shape = RoundedCornerShape(TideDockTokens.barCornerRadius)
                clip = true
            },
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
                .background(MaterialTheme.colorScheme.primaryContainer)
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
    val label = destination.label
    val icon = dockIconFor(
        route = destination.route,
        isSelected = isSelected
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val animatedWeight by animateFloatAsState(
            targetValue = if (isSelected) 1f else 0.8f,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "weight"
        )
        
        val animatedScale by animateFloatAsState(
            targetValue = if (isSelected) 1.15f else 1.0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "iconScale"
        )

        Box(
            modifier = Modifier
                .height(TideDockTokens.indicatorHeight)
                .graphicsLayer {
                    scaleX = animatedScale
                    scaleY = animatedScale
                    translationY = if (isSelected) with(density) { TideDockTokens.navSelectedIconTranslateY.toPx() } else 0f
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(TideDockTokens.navIconSize),
                tint = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                }
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
            modifier = Modifier.alpha(if (isSelected) 1f else 0.6f),
            color = if (isSelected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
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
        TideRoutes.REMINDERS -> if (isSelected) Icons.Filled.TaskAlt else Icons.Outlined.TaskAlt
        TideRoutes.TEMPLATES -> if (isSelected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
        TideRoutes.SETTINGS -> if (isSelected) Icons.Filled.Settings else Icons.Outlined.Settings
        else -> if (isSelected) Icons.Filled.Home else Icons.Outlined.Home
    }
}
