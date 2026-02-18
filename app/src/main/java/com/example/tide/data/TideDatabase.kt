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
        ScheduleEntity::class,
        ScheduledInstanceEntity::class,
        AlarmMapEntity::class,
        EventLogEntity::class,
        CadencePresetEntity::class,
        TemplateEntity::class
    ],
    version = 5,
    exportSchema = true
)
@TypeConverters(
    ReminderTypeConverter::class,
    ReminderPriorityConverter::class,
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

        @Volatile
        private var INSTANCE: TideDatabase? = null

        fun getInstance(context: Context): TideDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TideDatabase::class.java,
                    "tide.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build().also { INSTANCE = it }
            }
        }
    }
}
