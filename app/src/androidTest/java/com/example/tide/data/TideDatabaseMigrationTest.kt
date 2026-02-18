package com.example.tide.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TideDatabaseMigrationTest {

    @get:Rule
    val migrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        requireNotNull(TideDatabase::class.java.canonicalName),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate1To2_addsArchivedColumnWithDefaultValue() {
        val dbName = "migration-test"
        migrationTestHelper.createDatabase(dbName, 1).apply {
            execSQL(
                """
                INSERT INTO reminders (
                    id, title, notes, type, enabled, category, priority, createdAt, updatedAt, timezonePolicy
                ) VALUES (
                    'reminder_1', 'Test', NULL, 'ONE_SHOT', 1, 'Other', 'NORMAL', 0, 0, 'WALL_CLOCK_LOCAL'
                )
                """.trimIndent()
            )
            close()
        }

        val migrated = migrationTestHelper.runMigrationsAndValidate(
            dbName,
            2,
            true,
            TideDatabase.MIGRATION_1_2
        )

        migrated.query("SELECT archived FROM reminders WHERE id = 'reminder_1'").use { cursor ->
            assertEquals(1, cursor.count)
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test
    fun migrate2To3_addsDueAtColumnNullable() {
        val dbName = "migration-test-2-3"
        migrationTestHelper.createDatabase(dbName, 2).apply {
            execSQL(
                """
                INSERT INTO reminders (
                    id, title, notes, type, enabled, archived, category, priority, createdAt, updatedAt, timezonePolicy
                ) VALUES (
                    'reminder_2', 'Test', NULL, 'ONE_SHOT', 1, 0, 'Other', 'NORMAL', 0, 0, 'WALL_CLOCK_LOCAL'
                )
                """.trimIndent()
            )
            close()
        }

        val migrated = migrationTestHelper.runMigrationsAndValidate(
            dbName,
            3,
            true,
            TideDatabase.MIGRATION_2_3
        )

        migrated.query("SELECT dueAt FROM reminders WHERE id = 'reminder_2'").use { cursor ->
            assertEquals(1, cursor.count)
            cursor.moveToFirst()
            assertTrue(cursor.isNull(0))
        }
    }
}
