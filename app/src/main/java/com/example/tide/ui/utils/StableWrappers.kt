package com.example.tide.ui.utils

import androidx.compose.runtime.Immutable

/**
 * A wrapper for [List] that is marked as [Immutable].
 * This tells Compose that the list content will not change unless the [StableList] instance itself changes.
 * Use this to prevent unnecessary recompositions when passing lists to Composables.
 */
@Immutable
data class StableList<T>(val items: List<T> = emptyList()) : List<T> by items
