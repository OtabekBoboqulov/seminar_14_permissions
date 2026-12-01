package com.example.notes.ui.notes

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.notes.data.DatabaseProvider
import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

class NoteViewModel(private val dao: NoteDao) : ViewModel() {

    init {
        // Q11 debug counter. No android.util.Log here: the ViewModel must run in JVM tests (Q12).
        instancesCreated.incrementAndGet()
    }

    val notes: StateFlow<List<Note>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _error = MutableStateFlow<String?>(null)
    /** Validation message for the input field, null when the last input was fine. */
    val error: StateFlow<String?> = _error

    /**
     * Q12: validation lives here, not in the composable.
     * Returns true when the note was accepted (the UI then clears the field).
     */
    fun addNote(rawTitle: String): Boolean {
        val title = rawTitle.trim()
        val problem = when {
            title.isEmpty() -> "Title must not be blank"
            title.length > MAX_TITLE_LENGTH -> "Title is longer than $MAX_TITLE_LENGTH characters"
            else -> null
        }
        _error.value = problem
        if (problem != null) return false
        viewModelScope.launch { dao.insert(Note(title = title)) }
        return true
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch { dao.delete(note) }
    }

    companion object {
        const val MAX_TITLE_LENGTH = 100

        /** Debug counter for Q11: how many instances the screen caused. */
        val instancesCreated = AtomicInteger(0)

        /** The system only knows a no-argument constructor, so we tell it how to build ours. */
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as Application
                NoteViewModel(DatabaseProvider.getDatabase(app).noteDao())
            }
        }
    }
}
