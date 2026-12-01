package com.example.notes.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 -> v2: new column priority. Existing rows get 'NORMAL'. Plain SQL, no data loss. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE notes ADD COLUMN priority TEXT NOT NULL DEFAULT 'NORMAL'")
    }
}

// v2 -> v3 is an @AutoMigration (see AppDatabase.RenameBodyToContent).

/**
 * v3 -> v4: remove notes.updated_at.
 * SQLite only has ALTER TABLE ... DROP COLUMN since 3.35 (Android 14), and even there not for every
 * column, so the portable way is a table rebuild: create new, copy, drop old, rename, re-create indices.
 * The CREATE statements are copied from schemas/.../4.json, so validation finds exactly that schema.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `notes_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                "`content` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `pinned` INTEGER NOT NULL, " +
                "`notebookId` INTEGER, `priority` TEXT NOT NULL DEFAULT 'NORMAL', " +
                "FOREIGN KEY(`notebookId`) REFERENCES `notebooks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "INSERT INTO `notes_new` (`id`, `title`, `content`, `created_at`, `pinned`, `notebookId`, `priority`) " +
                "SELECT `id`, `title`, `content`, `created_at`, `pinned`, `notebookId`, `priority` FROM `notes`"
        )
        db.execSQL("DROP TABLE `notes`")
        db.execSQL("ALTER TABLE `notes_new` RENAME TO `notes`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_created_at` ON `notes` (`created_at`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_notebookId` ON `notes` (`notebookId`)")
    }
}

/** Every manual migration, in order. */
val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_3_4)
