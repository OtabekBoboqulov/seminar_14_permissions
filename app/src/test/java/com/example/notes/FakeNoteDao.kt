package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory stand-in for Room's DAO (slide 20): the "table" is a MutableStateFlow,
 * so every write makes the observing flows emit again, like Room's invalidation.
 */
class FakeNoteDao(initial: List<Note> = emptyList()) : NoteDao {
    val table = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override suspend fun insert(note: Note): Long {
        val id = if (note.id == 0L) nextId++ else note.id
        check(table.value.none { it.id == id }) { "UNIQUE constraint failed: notes.id" }
        table.value = table.value + note.copy(id = id)
        return id
    }

    override suspend fun insertAll(notes: List<Note>): List<Long> = notes.map { insert(it) }

    override suspend fun upsert(note: Note): Long =
        if (note.id != 0L && update(note) == 1) -1 else insert(note)

    override suspend fun update(note: Note): Int {
        if (table.value.none { it.id == note.id }) return 0
        table.value = table.value.map { if (it.id == note.id) note else it }
        return 1
    }

    override suspend fun delete(note: Note): Int = deleteById(note.id)

    override suspend fun deleteById(id: Long): Int {
        val before = table.value.size
        table.value = table.value.filterNot { it.id == id }
        return before - table.value.size
    }

    override fun observeAll(): Flow<List<Note>> = table
    override fun observeNewestFirst(): Flow<List<Note>> = table.map { l -> l.sortedByDescending { it.createdAt } }
    override suspend fun getById(id: Long): Note? = table.value.find { it.id == id }
    override fun search(q: String): Flow<List<Note>> =
        table.map { l -> l.filter { it.title.contains(q, ignoreCase = true) }.sortedByDescending { it.createdAt } }
    override suspend fun count(): Int = table.value.size
    override suspend fun createdAfter(timestamp: Long): List<Note> =
        table.value.filter { it.createdAt > timestamp }.sortedBy { it.createdAt }
    override suspend fun getAll(): List<Note> = table.value
    override fun getAllBlocking(): List<Note> = table.value
}
