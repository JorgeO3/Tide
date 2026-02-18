package com.example.tide.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

@Composable
fun ExpressiveDockFab(
    onActionSelected: (String) -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 135f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "rotation"
    )

    val fabScale by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fabScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            // Offset to sit perfectly within the Dock's FAB slot
            .offset(y = -(TideDockTokens.barBottomInset + (TideDockTokens.barHeight / 2f) - (TideDockTokens.fabSize / 2f)))
            .padding(horizontal = 24.dp)
            .wrapContentHeight(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // QUICK ACTIONS OVERLAY (Aligned to the right)
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = (TideDockTokens.fabSize + 24.dp))
        ) {
            FabOption(
                visible = isExpanded,
                icon = Icons.Default.AutoAwesome,
                label = "New Blueprint",
                color = MaterialTheme.colorScheme.tertiary,
                delay = 120,
                onClick = {
                    isExpanded = false
                    onActionSelected("BLUEPRINT")
                }
            )
            FabOption(
                visible = isExpanded,
                icon = Icons.Default.Cached,
                label = "New Routine",
                color = MaterialTheme.colorScheme.secondary,
                delay = 60,
                onClick = {
                    isExpanded = false
                    onActionSelected("ROUTINE")
                }
            )
            FabOption(
                visible = isExpanded,
                icon = Icons.Default.Assignment,
                label = "New Task",
                color = MaterialTheme.colorScheme.primary,
                delay = 0,
                onClick = {
                    isExpanded = false
                    onActionSelected("TASK")
                }
            )
        }

        // MAIN FAB (Stay in center)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(TideDockTokens.fabSize)
                .scale(fabScale)
                .graphicsLayer {
                    shadowElevation = if (isExpanded) 4f else 12f
                    shape = SuperellipseShape(0.6f)
                    clip = true
                }
                .background(
                    if (isExpanded) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
                .clickable(interactionSource = interactionSource, indication = LocalIndication.current) {
                    isExpanded = !isExpanded
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier
                    .size(32.dp)
                    .graphicsLayer { rotationZ = rotation },
                tint = if (isExpanded) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onPrimary
                }
            )
        }
    }
}

@Composable
private fun FabOption(
    visible: Boolean,
    icon: ImageVector,
    label: String,
    color: Color,
    delay: Int,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200, delay)) + 
                scaleIn(spring(Spring.DampingRatioMediumBouncy), initialScale = 0.5f) + 
                slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(250, delay)),
        exit = fadeOut(tween(150)) + 
               scaleOut(targetScale = 0.8f) + 
               slideOutVertically(targetOffsetY = { it / 2 })
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .graphicsLayer {
                    shape = RoundedCornerShape(20.dp)
                    clip = true
                }
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable { onClick() }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        brush = Brush.linearGradient(
                            listOf(color, color.copy(alpha = 0.8f))
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}
