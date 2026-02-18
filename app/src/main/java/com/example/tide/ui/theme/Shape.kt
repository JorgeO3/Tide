package com.example.tide.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// GEOMETRY TOKENS (MATERIAL 3 EXPRESSIVE LIKE)
val TideShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

// SPACING TOKENS (8DP GRID SYSTEM)
@Immutable
data class TideSpacing(
    val default: Dp = 0.dp,
    val tiny: Dp = 2.dp,
    val extraSmall: Dp = 4.dp,
    val small: Dp = 8.dp,
    val medium: Dp = 12.dp,
    val large: Dp = 16.dp,
    val extraLarge: Dp = 24.dp,
    val huge: Dp = 32.dp,
    val enormous: Dp = 48.dp,
    
    // Semantic Spacing
    val screenPadding: Dp = 24.dp,
    val cardPadding: Dp = 16.dp,
    val sectionSpacing: Dp = 24.dp,
    val itemSpacing: Dp = 12.dp
)

val LocalTideSpacing = staticCompositionLocalOf { TideSpacing() }
