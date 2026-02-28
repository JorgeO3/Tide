package com.example.tide.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.tide.settings.CategoryColorStyle
import com.example.tide.settings.CategoryColorToken
import com.example.tide.settings.ThemeMode
import com.example.tide.util.CategoryColorCodec
import kotlin.math.absoluteValue

@Immutable
data class TideExtendedColorScheme(
    val surfaceContainerLow: Color = Color.Unspecified,
    val surfaceContainer: Color = Color.Unspecified,
    val surfaceContainerHigh: Color = Color.Unspecified,
)

val LocalTideExtendedColorScheme = staticCompositionLocalOf { TideExtendedColorScheme() }
val LocalCategoryColorStyle = staticCompositionLocalOf { CategoryColorStyle.EXPRESSIVE }
val LocalCategoryColorOverrides = staticCompositionLocalOf { "" }

val MaterialTheme.extendedColorScheme: TideExtendedColorScheme
    @Composable
    @ReadOnlyComposable
    get() = LocalTideExtendedColorScheme.current

val MaterialTheme.spacing: TideSpacing
    @Composable
    @ReadOnlyComposable
    get() = LocalTideSpacing.current

val MaterialTheme.categoryColorStyle: CategoryColorStyle
    @Composable
    @ReadOnlyComposable
    get() = LocalCategoryColorStyle.current

val MaterialTheme.categoryColorOverrides: String
    @Composable
    @ReadOnlyComposable
    get() = LocalCategoryColorOverrides.current

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
)

private val DarkExtendedColorScheme = TideExtendedColorScheme(
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
)

private val LightExtendedColorScheme = TideExtendedColorScheme(
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
)

@Composable
fun TideTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useDynamicColor: Boolean = true,
    categoryColorStyle: CategoryColorStyle = CategoryColorStyle.EXPRESSIVE,
    categoryColorOverrides: String = "",
    content: @Composable () -> Unit
) {
    val isDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colorScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (isDarkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }
    val extendedColorScheme = if (isDarkTheme) DarkExtendedColorScheme else LightExtendedColorScheme
    
    val view = LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDarkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDarkTheme
        }
    }

    CompositionLocalProvider(
        LocalTideExtendedColorScheme provides extendedColorScheme,
        LocalCategoryColorStyle provides categoryColorStyle,
        LocalCategoryColorOverrides provides categoryColorOverrides,
        LocalTideSpacing provides TideSpacing()
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = TideShapes,
            typography = Typography,
            content = content
        )
    }
}

@Composable
fun categoryContainerColor(category: String): Color {
    val overrideToken = CategoryColorCodec.decode(MaterialTheme.categoryColorOverrides)[category.trim().lowercase()]
    val pair = if (overrideToken != null) {
        categoryColorPairForToken(overrideToken)
    } else {
        defaultCategoryColorPair(category)
    }
    return pair.first
}

@Composable
fun categoryOnContainerColor(category: String): Color {
    val overrideToken = CategoryColorCodec.decode(MaterialTheme.categoryColorOverrides)[category.trim().lowercase()]
    val pair = if (overrideToken != null) {
        categoryColorPairForToken(overrideToken)
    } else {
        defaultCategoryColorPair(category)
    }
    return pair.second
}

@Composable
private fun defaultCategoryColorPair(category: String): Pair<Color, Color> {
    val expressivePalette = listOf(
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer,
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer,
        MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    )
    val softPalette = listOf(
        MaterialTheme.extendedColorScheme.surfaceContainer to MaterialTheme.colorScheme.onSurface,
        MaterialTheme.extendedColorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface,
        MaterialTheme.extendedColorScheme.surfaceContainerLow to MaterialTheme.colorScheme.onSurface,
        MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    )
    val palette = if (MaterialTheme.categoryColorStyle == CategoryColorStyle.EXPRESSIVE) {
        expressivePalette
    } else {
        softPalette
    }
    return palette[category.lowercase().hashCode().absoluteValue % palette.size]
}

@Composable
private fun categoryColorPairForToken(token: CategoryColorToken): Pair<Color, Color> {
    return when (token) {
        CategoryColorToken.PRIMARY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        CategoryColorToken.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        CategoryColorToken.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        CategoryColorToken.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        CategoryColorToken.SURFACE -> {
            val container = if (MaterialTheme.categoryColorStyle == CategoryColorStyle.EXPRESSIVE) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.extendedColorScheme.surfaceContainer
            }
            val onContainer = if (MaterialTheme.categoryColorStyle == CategoryColorStyle.EXPRESSIVE) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            container to onContainer
        }
    }
}
