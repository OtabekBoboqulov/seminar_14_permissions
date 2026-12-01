package com.example.notes.data

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RenameColumn
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.AutoMigrationSpec

/**
 * Schema history (app/schemas):
 *  1  first exported schema
 *  2  notes.priority TEXT NOT NULL DEFAULT 'NORMAL'      MIGRATION_1_2 (manual)
 *  3  notes.body renamed to notes.content                AutoMigration(2, 3, RenameBodyToContent)
 *  4  notes.updated_at removed                          MIGRATION_3_4 (manual table rebuild)
 */
@Database(
    entities = [Note::class, Contact::class, Notebook::class, Tag::class, NoteTagCrossRef::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 2, to = 3, spec = AppDatabase.RenameBodyToContent::class),
    ],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun contactDao(): ContactDao
    abstract fun notebookDao(): NotebookDao
    abstract fun tagDao(): TagDao

    /** A rename is ambiguous (drop + add, or rename?), so Room needs to be told. */
    @RenameColumn(tableName = "notes", fromColumnName = "body", toColumnName = "content")
    class RenameBodyToContent : AutoMigrationSpec
}
