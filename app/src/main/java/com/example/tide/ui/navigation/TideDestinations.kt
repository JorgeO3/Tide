package com.example.tide.ui.navigation

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.tide.R

object TideRoutes {
    const val HOME = "home"
    const val ONE_SHOT = "one_shot"
    const val RECURRING = "recurring"
    const val TEMPLATES = "templates"
    const val SETTINGS = "settings"

    const val RELIABILITY_STATUS = "reliability_status"
    const val CADENCE_PRESETS = "cadence_presets"
    const val EXPORT_IMPORT = "export_import"
    const val EVENT_LOG = "event_log"

    private const val REMINDER_FORM_BASE = "reminder_form"
    private const val REMINDER_DETAIL_BASE = "reminder_detail"
    const val REMINDER_FORM = "$REMINDER_FORM_BASE?mode={mode}&reminderId={reminderId}"
    const val REMINDER_DETAIL = "$REMINDER_DETAIL_BASE/{reminderId}"

    fun reminderForm(mode: String = "create", reminderId: String? = null): String {
        return if (reminderId.isNullOrBlank()) {
            "$REMINDER_FORM_BASE?mode=$mode"
        } else {
            "$REMINDER_FORM_BASE?mode=$mode&reminderId=${Uri.encode(reminderId)}"
        }
    }

    fun reminderDetail(reminderId: String): String {
        return "$REMINDER_DETAIL_BASE/${Uri.encode(reminderId)}"
    }
}

data class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

val topLevelDestinations = listOf(
    TopLevelDestination(TideRoutes.HOME, R.string.home_title, Icons.Filled.Home),
    TopLevelDestination(TideRoutes.ONE_SHOT, R.string.one_shot_title, Icons.Filled.Notifications),
    TopLevelDestination(TideRoutes.RECURRING, R.string.recurring_title, Icons.Filled.Repeat),
    TopLevelDestination(TideRoutes.TEMPLATES, R.string.templates_title, Icons.Filled.ViewModule),
    TopLevelDestination(TideRoutes.SETTINGS, R.string.settings_title, Icons.Filled.Settings)
)
