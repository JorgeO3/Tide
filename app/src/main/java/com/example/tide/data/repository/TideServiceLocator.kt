package com.example.tide.data.repository

import android.annotation.SuppressLint
import android.content.Context
import com.example.tide.data.TideDatabase

object TideServiceLocator {
    @SuppressLint("StaticFieldLeak")
    @Volatile
    private var reminderRepository: ReminderRepository? = null

    @SuppressLint("StaticFieldLeak")
    @Volatile
    private var settingsRepository: SettingsRepository? = null

    @SuppressLint("StaticFieldLeak")
    @Volatile
    private var reliabilityRepository: ReliabilityRepository? = null

    fun reminderRepository(context: Context): ReminderRepository {
        return reminderRepository ?: synchronized(this) {
            reminderRepository ?: run {
                val db = TideDatabase.getInstance(context.applicationContext)
                ReminderRepository(
                    context = context.applicationContext,
                    database = db,
                    reminderDao = db.reminderDao(),
                    checklistItemDao = db.checklistItemDao(),
                    reminderAttachmentDao = db.reminderAttachmentDao(),
                    scheduleDao = db.scheduleDao(),
                    templateDao = db.templateDao(),
                    scheduledInstanceDao = db.scheduledInstanceDao(),
                    cadencePresetDao = db.cadencePresetDao(),
                    eventLogDao = db.eventLogDao()
                ).also { reminderRepository = it }
            }
        }
    }

    fun settingsRepository(context: Context): SettingsRepository {
        return settingsRepository ?: synchronized(this) {
            settingsRepository ?: SettingsRepository(
                context = context.applicationContext
            ).also { settingsRepository = it }
        }
    }

    fun reliabilityRepository(context: Context): ReliabilityRepository {
        return reliabilityRepository ?: synchronized(this) {
            reliabilityRepository ?: ReliabilityRepository(
                context = context.applicationContext
            ).also { reliabilityRepository = it }
        }
    }
}
