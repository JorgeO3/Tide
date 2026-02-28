package com.example.tide.data

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import com.example.tide.data.dao.*
import com.example.tide.data.entity.*
import com.example.tide.data.entity.converters.*

@Database(
    entities = [
        ReminderEntity::class,
        ChecklistItemEntity::class,
        ReminderAttachmentEntity::class,
        ScheduleEntity::class,
        ScheduledInstanceEntity::class,
        AlarmMapEntity::class,
        EventLogEntity::class,
        CadencePresetEntity::class,
        TemplateEntity::class
    ],
    version = 10,
    exportSchema = true
)
@TypeConverters(
    ReminderTypeConverter::class,
    ReminderPriorityConverter::class,
    ReminderSoundConverter::class,
    QuickActionTypeConverter::class,
    TimezonePolicyConverter::class,
    RecurrenceRuleConverter::class,
    InstantConverter::class,
    LocalTimeConverter::class,
    DayOfWeekConverter::class,
    RecurrenceUnitConverter::class,
    LongListConverter::class
)
abstract class TideDatabase : RoomDatabase() {
    abstract fun reminderDao(): ReminderDao
    abstract fun checklistItemDao(): ChecklistItemDao
    abstract fun reminderAttachmentDao(): ReminderAttachmentDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun scheduledInstanceDao(): ScheduledInstanceDao
    abstract fun alarmMapDao(): AlarmMapDao
    abstract fun eventLogDao(): EventLogDao
    abstract fun cadencePresetDao(): CadencePresetDao
    abstract fun templateDao(): TemplateDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN archived INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN dueAt INTEGER"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_scheduled_instances_status_scheduledAt ON scheduled_instances(status, scheduledAt)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_reminders_archived_updatedAt ON reminders(archived, updatedAt)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_reminders_type_archived_updatedAt ON reminders(type, archived, updatedAt)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Recreate alarm_map without the redundant `id` column,
                // using `instanceId` directly as the primary key.
                db.execSQL("CREATE TABLE IF NOT EXISTS `alarm_map_new` (`instanceId` TEXT NOT NULL, `requestCode` INTEGER NOT NULL, `pendingIntentKey` TEXT NOT NULL, `scheduledAt` INTEGER NOT NULL, PRIMARY KEY(`instanceId`), FOREIGN KEY(`instanceId`) REFERENCES `scheduled_instances`(`instanceId`) ON DELETE CASCADE)")
                db.execSQL("INSERT INTO `alarm_map_new` (instanceId, requestCode, pendingIntentKey, scheduledAt) SELECT instanceId, requestCode, pendingIntentKey, scheduledAt FROM `alarm_map`")
                db.execSQL("DROP TABLE `alarm_map`")
                db.execSQL("ALTER TABLE `alarm_map_new` RENAME TO `alarm_map`")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_event_logs_timestamp ON event_logs(timestamp)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_event_logs_reminderId_eventType_timestamp ON event_logs(reminderId, eventType, timestamp)"
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN isSticky INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN quickActionType TEXT"
                )
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN quickActionData TEXT"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN tags TEXT"
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN notificationSound TEXT"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `checklist_items` (
                        `id` TEXT NOT NULL,
                        `reminderId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `isDone` INTEGER NOT NULL,
                        `position` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`reminderId`) REFERENCES `reminders`(`id`) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_checklist_items_reminderId_position ON checklist_items(reminderId, position)"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminder_attachments` (
                        `id` TEXT NOT NULL,
                        `reminderId` TEXT NOT NULL,
                        `contentUri` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `mimeType` TEXT,
                        `sizeBytes` INTEGER,
                        `position` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`reminderId`) REFERENCES `reminders`(`id`) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_reminder_attachments_reminderId_position ON reminder_attachments(reminderId, position)"
                )
            }
        }

        @Volatile
        private var INSTANCE: TideDatabase? = null

        fun getInstance(context: Context): TideDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TideDatabase::class.java,
                    "tide.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10
                    )
                    .build().also { INSTANCE = it }
            }
        }
    }
}
