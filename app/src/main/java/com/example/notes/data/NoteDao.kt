package com.example.notes.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    /** Returns the new row id. Default conflict strategy = ABORT. */
    @Insert
    suspend fun insert(note: Note): Long

    /** Returns one row id per inserted note. */
    @Insert
    suspend fun insertAll(notes: List<Note>): List<Long>

    /** Returns the number of rows changed (0 if the id does not exist). */
    @Update
    suspend fun update(note: Note): Int

    /** Returns the number of rows deleted. */
    @Delete
    suspend fun delete(note: Note): Int

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT * FROM notes")
    fun observeAll(): Flow<List<Note>>
}
