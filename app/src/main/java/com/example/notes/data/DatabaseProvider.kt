package com.example.notes.data

import android.content.Context
import android.util.Log
import androidx.room.Room
import com.example.notes.BuildConfig
import java.util.concurrent.Executors

/** One database instance for the whole app (slide 14). */
object DatabaseProvider {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getDatabase(context: Context): AppDatabase =
        INSTANCE ?: synchronized(this) {
            INSTANCE ?: build(context).also { INSTANCE = it }
        }

    private fun build(context: Context): AppDatabase {
        val builder = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "note_database",
        ).addMigrations(*ALL_MIGRATIONS)
        if (BuildConfig.DEBUG) {
            // Q25: DEBUG ONLY. If a migration is missing, wipe and recreate instead of crashing.
            // Never in release: it silently deletes every user's notes.
            builder.fallbackToDestructiveMigration(dropAllTables = true)
            // Q14: log every SQL statement Room executes, with its bound arguments (debug only)
            builder.setQueryCallback(
                { sql, args -> Log.d("RoomSQL", "$sql  args=$args") },
                Executors.newSingleThreadExecutor(),
            )
        }
        return builder.build()
    }
}
