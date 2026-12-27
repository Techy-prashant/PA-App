package `in`.prashant.paapp.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [TaskEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(RoomTypeConverters::class)
abstract class PAAppDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao

    companion object {
        const val DATABASE_NAME = "pa_app.db"

        fun create(context: Context): PAAppDatabase = Room.databaseBuilder(
            context.applicationContext,
            PAAppDatabase::class.java,
            DATABASE_NAME,
        ).build()
    }
}
