package com.example.notes.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    /** Returns the new row id. Default conflict strategy = ABORT. */
    @Insert
    suspend fun insert(note: Note): Long

    /** Returns one row id per inserted note. */
    @Insert
    suspend fun insertAll(notes: List<Note>): List<Long>

    /** Insert, or update the existing row with the same id (never deletes, unlike REPLACE). */
    @Upsert
    suspend fun upsert(note: Note): Long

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

    // ---- Q7/Q8: the same query as suspend and as a blocking call ----

    @Query("SELECT * FROM notes")
    suspend fun getAll(): List<Note>

    /** Blocking: runs on the calling thread. Crashes on the main thread. */
    @Query("SELECT * FROM notes")
    fun getAllBlocking(): List<Note>

    // ---- Q6: queries for the search box ----

    @Query("SELECT * FROM notes ORDER BY created_at DESC")
    fun observeNewestFirst(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getById(id: Long): Note?

    @Query("SELECT * FROM notes WHERE title LIKE '%' || :q || '%' ORDER BY created_at DESC")
    fun search(q: String): Flow<List<Note>>

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun count(): Int

    @Query("SELECT * FROM notes WHERE created_at > :timestamp ORDER BY created_at")
    suspend fun createdAfter(timestamp: Long): List<Note>
}
