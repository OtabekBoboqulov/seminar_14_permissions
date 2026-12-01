package com.example.notes.ui.notes

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.notes.data.DatabaseProvider
import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

class NoteViewModel(private val dao: NoteDao) : ViewModel() {

    init {
        instancesCreated.incrementAndGet()
        Log.i("SEMINAR", "Q11 NoteViewModel created, hashCode=${hashCode()}")
    }

    val notes: StateFlow<List<Note>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addNote(title: String) {
        viewModelScope.launch { dao.insert(Note(title = title)) }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch { dao.delete(note) }
    }

    companion object {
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
