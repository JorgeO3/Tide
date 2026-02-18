package com.example.tide.ui.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

object TideRoutes {
    const val HOME = "home"
    const val REMINDERS = "reminders"
    const val TEMPLATES = "templates"
    const val SETTINGS = "settings"

    const val RELIABILITY_STATUS = "reliability_status"
    const val CADENCE_PRESETS = "cadence_presets"
    const val EXPORT_IMPORT = "export_import"
    const val EVENT_LOG = "event_log"

    private const val REMINDER_FORM_BASE = "reminder_form"
    private const val REMINDER_DETAIL_BASE = "reminder_detail"
    private const val TEMPLATE_FORM_BASE = "template_form"
    const val REMINDER_FORM = "$REMINDER_FORM_BASE?mode={mode}&reminderId={reminderId}&initialType={initialType}"
    const val REMINDER_DETAIL = "$REMINDER_DETAIL_BASE/{reminderId}"
    const val TEMPLATE_FORM = "$TEMPLATE_FORM_BASE?templateId={templateId}"

    fun reminderForm(
        mode: String = "create", 
        reminderId: String? = null,
        initialType: String? = null
    ): String {
        val base = "$REMINDER_FORM_BASE?mode=$mode"
        val withId = if (reminderId.isNullOrBlank()) base else "$base&reminderId=${Uri.encode(reminderId)}"
        return if (initialType.isNullOrBlank()) withId else "$withId&initialType=$initialType"
    }

    fun templateForm(templateId: String? = null): String {
        return if (templateId.isNullOrBlank()) TEMPLATE_FORM_BASE else "$TEMPLATE_FORM_BASE?templateId=${Uri.encode(templateId)}"
    }

    fun reminderDetail(reminderId: String): String {
        return "$REMINDER_DETAIL_BASE/${Uri.encode(reminderId)}"
    }
}

data class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

val dockDestinations = listOf(
    TopLevelDestination(TideRoutes.HOME, "Home", Icons.Rounded.Home),
    TopLevelDestination(TideRoutes.REMINDERS, "Reminders", Icons.Rounded.Notifications),
    TopLevelDestination(TideRoutes.TEMPLATES, "Templates", Icons.Rounded.Layers),
    TopLevelDestination(TideRoutes.SETTINGS, "Settings", Icons.Rounded.Settings)
)
