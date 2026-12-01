package com.example.notes.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [Note::class, Contact::class, Notebook::class, Tag::class, NoteTagCrossRef::class], version = 2, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun contactDao(): ContactDao
    abstract fun notebookDao(): NotebookDao
    abstract fun tagDao(): TagDao
}
