package com.example.notes.data

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RenameColumn
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.AutoMigrationSpec
import com.example.notes.data.users.UserDao
import com.example.notes.data.users.UserEntity

/**
 * Schema history (app/schemas):
 *  1  first exported schema
 *  2  notes.priority TEXT NOT NULL DEFAULT 'NORMAL'      MIGRATION_1_2 (manual)
 *  3  notes.body renamed to notes.content                AutoMigration(2, 3, RenameBodyToContent)
 *  4  notes.updated_at removed                          MIGRATION_3_4 (manual table rebuild)
 *  5  new table users (GitHub cache)                     AutoMigration(4, 5)
 */
@Database(
    entities = [Note::class, Contact::class, Notebook::class, Tag::class, NoteTagCrossRef::class, UserEntity::class],
    version = 5,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 2, to = 3, spec = AppDatabase.RenameBodyToContent::class),
        AutoMigration(from = 4, to = 5), // a new table needs no spec
    ],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun contactDao(): ContactDao
    abstract fun notebookDao(): NotebookDao
    abstract fun tagDao(): TagDao
    abstract fun userDao(): UserDao

    /** A rename is ambiguous (drop + add, or rename?), so Room needs to be told. */
    @RenameColumn(tableName = "notes", fromColumnName = "body", toColumnName = "content")
    class RenameBodyToContent : AutoMigrationSpec
}
