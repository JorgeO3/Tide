package com.example.tide.widgets

import android.content.Context

data class TideWidgetConfig(
    val maxItems: Int,
    val showDoneAction: Boolean,
    val showSnoozeAction: Boolean,
    val title: String = "",
    val categoryFilter: String = "",
    val importantOnly: Boolean = false,
    val showRelativeTime: Boolean = true
)

object TideWidgetPreferences {
    private const val FILE_NAME = "tide_widget_prefs"

    fun read(
        context: Context,
        appWidgetId: Int,
        fallback: TideWidgetConfig
    ): TideWidgetConfig {
        if (appWidgetId <= 0) return fallback
        val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        val maxItems = prefs.getInt(key(appWidgetId, "max_items"), fallback.maxItems).coerceIn(1, 8)
        val showDoneAction = prefs.getBoolean(key(appWidgetId, "show_done"), fallback.showDoneAction)
        val showSnoozeAction = prefs.getBoolean(key(appWidgetId, "show_snooze"), fallback.showSnoozeAction)
        val title = prefs.getString(key(appWidgetId, "title"), fallback.title).orEmpty()
        val categoryFilter = prefs.getString(
            key(appWidgetId, "category_filter"),
            fallback.categoryFilter
        ).orEmpty()
        val importantOnly = prefs.getBoolean(key(appWidgetId, "important_only"), fallback.importantOnly)
        val showRelativeTime = prefs.getBoolean(
            key(appWidgetId, "show_relative_time"),
            fallback.showRelativeTime
        )
        return TideWidgetConfig(
            maxItems = maxItems,
            showDoneAction = showDoneAction,
            showSnoozeAction = showSnoozeAction,
            title = title,
            categoryFilter = categoryFilter,
            importantOnly = importantOnly,
            showRelativeTime = showRelativeTime
        )
    }

    fun write(
        context: Context,
        appWidgetId: Int,
        config: TideWidgetConfig
    ) {
        if (appWidgetId <= 0) return
        val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(key(appWidgetId, "max_items"), config.maxItems.coerceIn(1, 8))
            .putBoolean(key(appWidgetId, "show_done"), config.showDoneAction)
            .putBoolean(key(appWidgetId, "show_snooze"), config.showSnoozeAction)
            .putString(key(appWidgetId, "title"), config.title.trim())
            .putString(key(appWidgetId, "category_filter"), config.categoryFilter.trim())
            .putBoolean(key(appWidgetId, "important_only"), config.importantOnly)
            .putBoolean(key(appWidgetId, "show_relative_time"), config.showRelativeTime)
            .apply()
    }

    fun clear(context: Context, appWidgetId: Int) {
        if (appWidgetId <= 0) return
        val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(key(appWidgetId, "max_items"))
            .remove(key(appWidgetId, "show_done"))
            .remove(key(appWidgetId, "show_snooze"))
            .remove(key(appWidgetId, "title"))
            .remove(key(appWidgetId, "category_filter"))
            .remove(key(appWidgetId, "important_only"))
            .remove(key(appWidgetId, "show_relative_time"))
            .apply()
    }

    private fun key(appWidgetId: Int, suffix: String): String = "${appWidgetId}_$suffix"
}
