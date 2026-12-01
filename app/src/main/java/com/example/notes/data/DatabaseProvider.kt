package com.example.notes.data

import android.content.Context
import androidx.room.Room

/** One database instance for the whole app (slide 14). */
object DatabaseProvider {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getDatabase(context: Context): AppDatabase =
        INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "note_database",
            ).build().also { INSTANCE = it }
        }
}
