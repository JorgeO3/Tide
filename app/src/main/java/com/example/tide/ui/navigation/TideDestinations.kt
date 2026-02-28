package com.example.tide.ui.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.tide.R

object TideRoutes {
    const val HOME = "home"
    const val REMINDERS = "reminders"
    const val TEMPLATES = "templates"
    const val SETTINGS = "settings"

    const val RELIABILITY_STATUS = "reliability_status"
    const val CADENCE_PRESETS = "cadence_presets"
    const val EXPORT_IMPORT = "export_import"
    const val EVENT_LOG = "event_log"
    const val HABITS_DASHBOARD = "habits_dashboard"
    const val CALENDAR = "calendar"

    private const val REMINDER_FORM_BASE = "reminder_form"
    private const val REMINDER_DETAIL_BASE = "reminder_detail"
    private const val TEMPLATE_FORM_BASE = "template_form"
    const val REMINDER_DETAIL = "$REMINDER_DETAIL_BASE/{reminderId}"
    const val TEMPLATE_FORM = "$TEMPLATE_FORM_BASE?templateId={templateId}"
    const val REMINDER_FORM = "$REMINDER_FORM_BASE?mode={mode}&reminderId={reminderId}&initialType={initialType}&templateId={templateId}"

    fun reminderForm(
        mode: String = "create", 
        reminderId: String? = null,
        initialType: String? = null,
        templateId: String? = null
    ): String {
        val base = "$REMINDER_FORM_BASE?mode=$mode"
        val withId = if (reminderId.isNullOrBlank()) base else "$base&reminderId=${Uri.encode(reminderId)}"
        val withType = if (initialType.isNullOrBlank()) withId else "$withId&initialType=$initialType"
        return if (templateId.isNullOrBlank()) withType else "$withType&templateId=${Uri.encode(templateId)}"
    }

    fun templateForm(templateId: String? = null): String {
        return if (templateId.isNullOrBlank()) TEMPLATE_FORM_BASE else "$TEMPLATE_FORM_BASE?templateId=${Uri.encode(templateId)}"
    }

    fun reminderDetail(reminderId: String): String {
        return "$REMINDER_DETAIL_BASE/${Uri.encode(reminderId)}"
    }

    fun reminderDeepLink(reminderId: String): String {
        return "tide://reminder/${Uri.encode(reminderId)}"
    }

    const val REMINDER_DETAIL_DEEP_LINK = "tide://reminder/{reminderId}"
}

data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
)

val dockDestinations = listOf(
    TopLevelDestination(TideRoutes.HOME, R.string.nav_overview, Icons.Rounded.Home),
    TopLevelDestination(TideRoutes.REMINDERS, R.string.nav_schedule, Icons.Rounded.Notifications),
    TopLevelDestination(TideRoutes.TEMPLATES, R.string.nav_blueprints, Icons.Rounded.Layers),
    TopLevelDestination(TideRoutes.SETTINGS, R.string.nav_preferences, Icons.Rounded.Settings)
)
