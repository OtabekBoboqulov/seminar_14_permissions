package com.example.notes.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 -> v2: new column priority. Existing rows get 'NORMAL'. Plain SQL, no data loss. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE notes ADD COLUMN priority TEXT NOT NULL DEFAULT 'NORMAL'")
    }
}

/** Every manual migration, in order. */
val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2)
