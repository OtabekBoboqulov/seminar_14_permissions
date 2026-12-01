package com.example.notes.data

import kotlinx.coroutines.flow.Flow

/**
 * Q28: the only class the ViewModel talks to. It hides Room behind plain functions,
 * so the ViewModel can be tested on the JVM with a fake DAO.
 */
class NoteRepository(private val dao: NoteDao) {

    /** All notes, or only those whose title contains [query]. Re-emits after every write. */
    fun observeNotes(query: String): Flow<List<Note>> =
        if (query.isBlank()) dao.observeAll() else dao.search(query.trim())

    suspend fun add(title: String, body: String = "", notebookId: Long? = null): Long =
        dao.insert(Note(title = title, body = body, notebookId = notebookId))

    suspend fun delete(id: Long): Boolean = dao.deleteById(id) == 1

    suspend fun count(): Int = dao.count()
}
