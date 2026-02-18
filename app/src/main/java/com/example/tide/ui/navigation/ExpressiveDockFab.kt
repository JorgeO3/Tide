package com.example.tide.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.tide.R

@Composable
fun ExpressiveDockFab(
    onActionSelected: (String) -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 135f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "rotation"
    )

    Box(
        modifier = Modifier
            .navigationBarsPadding()
            .offset(y = (-54).dp)
            .wrapContentSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // QUICK ACTIONS OVERLAY
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(bottom = 80.dp)
        ) {
            FabOption(
                visible = isExpanded,
                icon = Icons.Default.AutoAwesome,
                label = "New Blueprint",
                color = MaterialTheme.colorScheme.tertiary,
                delay = 150,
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
                delay = 100,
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
                delay = 50,
                onClick = {
                    isExpanded = false
                    onActionSelected("TASK")
                }
            )
        }

        // MAIN FAB
        FloatingActionButton(
            onClick = { isExpanded = !isExpanded },
            interactionSource = interactionSource,
            modifier = Modifier
                .size(TideDockTokens.fabSize)
                .graphicsLayer {
                    rotationZ = rotation
                },
            shape = RoundedCornerShape(TideDockTokens.fabCornerRadius),
            containerColor = if (isExpanded) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.tertiary,
            contentColor = if (isExpanded) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onTertiary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(32.dp)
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
        enter = fadeIn(tween(200, delay)) + scaleIn(spring(Spring.DampingRatioMediumBouncy), initialScale = 0.5f) + slideInVertically(initialOffsetY = { it / 2 }),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.8f) + slideOutVertically(targetOffsetY = { it / 2 })
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f))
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
                    .background(color, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}