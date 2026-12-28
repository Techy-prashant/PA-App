package `in`.prashant.paapp.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TaskEntity::class,
        TaskOccurrenceEntity::class,
        ReminderEntity::class,
        FocusAlarmEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(RoomTypeConverters::class)
abstract class PAAppDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao
    abstract fun taskOccurrenceDao(): TaskOccurrenceDao
    abstract fun reminderDao(): ReminderDao
    abstract fun focusAlarmDao(): FocusAlarmDao

    companion object {
        const val DATABASE_NAME = "pa_app.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE tasks ADD COLUMN repeat_type TEXT NOT NULL DEFAULT 'NONE'",
                )
                db.execSQL(
                    "ALTER TABLE tasks ADD COLUMN recurrence_weekdays INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE tasks ADD COLUMN recurrence_start_date TEXT",
                )
                db.execSQL(
                    "ALTER TABLE tasks ADD COLUMN recurrence_end_date TEXT",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS task_occurrences (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        task_id INTEGER NOT NULL,
                        original_date TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        rescheduled_date TEXT,
                        rescheduled_time INTEGER,
                        updated_at INTEGER NOT NULL,
                        FOREIGN KEY(task_id) REFERENCES tasks(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_task_occurrences_task_id_original_date ON task_occurrences(task_id, original_date)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_task_occurrences_rescheduled_date ON task_occurrences(rescheduled_date)",
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS reminders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT,
                        scheduled_date TEXT NOT NULL,
                        scheduled_time INTEGER NOT NULL,
                        linked_task_id INTEGER,
                        is_completed INTEGER NOT NULL DEFAULT 0,
                        scheduling_mode TEXT NOT NULL DEFAULT 'FLEXIBLE_WORKMANAGER',
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL,
                        FOREIGN KEY(linked_task_id) REFERENCES tasks(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_reminders_scheduled_date_scheduled_time ON reminders(scheduled_date, scheduled_time)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_reminders_linked_task_id ON reminders(linked_task_id)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_reminders_is_completed ON reminders(is_completed)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS focus_alarms (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        label TEXT NOT NULL,
                        hour INTEGER NOT NULL,
                        minute INTEGER NOT NULL,
                        repeat_weekdays INTEGER NOT NULL DEFAULT 0,
                        is_enabled INTEGER NOT NULL DEFAULT 1,
                        snooze_duration_minutes INTEGER NOT NULL DEFAULT 10,
                        snoozed_until_epoch_millis INTEGER,
                        ringing_started_at_millis INTEGER,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_focus_alarms_is_enabled_hour_minute ON focus_alarms(is_enabled, hour, minute)",
                )
            }
        }

        fun create(context: Context): PAAppDatabase = Room.databaseBuilder(
            context.applicationContext,
            PAAppDatabase::class.java,
            DATABASE_NAME,
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()
    }
}
