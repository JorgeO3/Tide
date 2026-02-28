package com.example.tide.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import com.example.tide.data.entity.QuickActionType

object ReminderQuickActionExecutor {
    fun execute(
        context: Context,
        quickActionType: QuickActionType?,
        quickActionData: String?
    ): Boolean {
        val type = quickActionType ?: return false
        val data = quickActionData?.trim().orEmpty()

        return runCatching {
            when (type) {
                QuickActionType.URL -> {
                    val uri = parseUrl(data) ?: return false
                    launch(context, Intent(Intent.ACTION_VIEW, uri))
                }
                QuickActionType.PHONE_DIAL -> {
                    val number = data.filter { it.isDigit() || it == '+' }
                    if (number.isBlank()) return false
                    launch(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
                }
                QuickActionType.OPEN_APP_PACKAGE -> {
                    if (data.isBlank()) return false
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(data) ?: return false
                    launch(context, launchIntent)
                }
                QuickActionType.SET_TIMER -> {
                    val minutes = data.toIntOrNull()?.coerceIn(1, 12 * 60) ?: 25
                    launch(
                        context,
                        Intent(AlarmClock.ACTION_SET_TIMER).apply {
                            putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
                            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        }
                    )
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun parseUrl(value: String): Uri? {
        if (value.isBlank()) return null
        val normalized = if (value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true)
        ) {
            value
        } else {
            "https://$value"
        }
        return Uri.parse(normalized)
    }

    private fun launch(context: Context, intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
