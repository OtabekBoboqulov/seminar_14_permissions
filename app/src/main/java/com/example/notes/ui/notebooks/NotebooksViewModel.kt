package com.example.notes.ui.notebooks

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.notes.data.DatabaseProvider
import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import com.example.notes.data.Notebook
import com.example.notes.data.NotebookDao
import com.example.notes.data.NotebookWithNotes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotebooksViewModel(
    private val notebookDao: NotebookDao,
    private val noteDao: NoteDao,
) : ViewModel() {

    val notebooks: StateFlow<List<NotebookWithNotes>> = notebookDao.observeNotebooksWithNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addNotebook(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { notebookDao.insert(Notebook(name = name.trim())) }
    }

    fun addNote(notebookId: Long, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { noteDao.insert(Note(title = title.trim(), notebookId = notebookId)) }
    }

    /** CASCADE: the database deletes the notebook's notes too. */
    fun deleteNotebook(id: Long) {
        viewModelScope.launch { notebookDao.deleteById(id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val db = DatabaseProvider.getDatabase(this[APPLICATION_KEY] as Application)
                NotebooksViewModel(db.notebookDao(), db.noteDao())
            }
        }
    }
}
