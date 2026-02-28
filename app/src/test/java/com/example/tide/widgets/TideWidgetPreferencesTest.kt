package com.example.tide.widgets

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TideWidgetPreferencesTest {

    private lateinit var context: Context

    private val fallback = TideWidgetConfig(
        maxItems = 5,
        showDoneAction = true,
        showSnoozeAction = true,
        title = "Tide",
        categoryFilter = "",
        importantOnly = false,
        showRelativeTime = true
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("tide_widget_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `read returns fallback when widget has no saved config`() {
        val config = TideWidgetPreferences.read(
            context = context,
            appWidgetId = 300,
            fallback = fallback
        )

        assertEquals(fallback, config)
    }

    @Test
    fun `write persists advanced per-instance config`() {
        val saved = TideWidgetConfig(
            maxItems = 8,
            showDoneAction = false,
            showSnoozeAction = true,
            title = "Work Focus",
            categoryFilter = "work",
            importantOnly = true,
            showRelativeTime = false
        )

        TideWidgetPreferences.write(
            context = context,
            appWidgetId = 301,
            config = saved
        )

        val reloaded = TideWidgetPreferences.read(
            context = context,
            appWidgetId = 301,
            fallback = fallback
        )

        assertEquals(saved, reloaded)
    }

    @Test
    fun `clear drops saved config for widget instance`() {
        val saved = fallback.copy(
            title = "Personal",
            categoryFilter = "personal",
            importantOnly = true,
            showRelativeTime = false
        )
        TideWidgetPreferences.write(context, 302, saved)

        TideWidgetPreferences.clear(context, 302)

        val cleared = TideWidgetPreferences.read(context, 302, fallback)
        assertEquals(fallback, cleared)
    }
}
