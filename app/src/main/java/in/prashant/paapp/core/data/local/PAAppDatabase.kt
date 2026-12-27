package `in`.prashant.paapp.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TaskEntity::class, TaskOccurrenceEntity::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(RoomTypeConverters::class)
abstract class PAAppDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao
    abstract fun taskOccurrenceDao(): TaskOccurrenceDao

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

        fun create(context: Context): PAAppDatabase = Room.databaseBuilder(
            context.applicationContext,
            PAAppDatabase::class.java,
            DATABASE_NAME,
        )
            .addMigrations(MIGRATION_1_2)
            .build()
    }
}
