package com.example.notes.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "notebooks")
data class Notebook(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

/** One notebook with all its notes (slide 23). Room fills [notes] with a second query. */
data class NotebookWithNotes(
    @Embedded val notebook: Notebook,
    @Relation(parentColumn = "id", entityColumn = "notebookId")
    val notes: List<Note>,
)

@Dao
interface NotebookDao {
    @Insert
    suspend fun insert(notebook: Notebook): Long

    /** Q19: looks like an upsert, but on conflict SQLite DELETES the old row, then inserts. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(notebook: Notebook): Long

    /** Q19: a real upsert: INSERT, and on a key conflict an UPDATE of the existing row. */
    @Upsert
    suspend fun upsert(notebook: Notebook): Long

    @Delete
    suspend fun delete(notebook: Notebook): Int

    @Query("DELETE FROM notebooks WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    /** Two queries (notebooks, then their notes) in one transaction -> a consistent snapshot. */
    @Transaction
    @Query("SELECT * FROM notebooks ORDER BY name")
    fun observeNotebooksWithNotes(): Flow<List<NotebookWithNotes>>
}
