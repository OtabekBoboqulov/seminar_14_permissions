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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class NoteViewModel(
    private val dao: NoteDao,
    /** Q14: how long the search box must be quiet before Room is queried. */
    searchDebounceMs: Long = SEARCH_DEBOUNCE_MS,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    init {
        // Q11 debug counter. No android.util.Log here: the ViewModel must run in JVM tests (Q12).
        instancesCreated.incrementAndGet()
    }

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    fun onQueryChange(text: String) {
        _query.value = text
    }

    private val _sortOrder = MutableStateFlow<SortOrder>(SortOrder.NewestFirst)
    val sortOrder: StateFlow<SortOrder> = _sortOrder

    fun onSortOrderChange(order: SortOrder) {
        _sortOrder.value = order
    }

    /** Q14: query -> debounce -> flatMapLatest (cancels the previous search). */
    private val matchingNotes = _query
        .debounce(searchDebounceMs)
        .flatMapLatest { q -> if (q.isBlank()) dao.observeAll() else dao.search(q.trim()) }

    /** Q15: rows from Room + the chosen order -> UI models. */
    val notes: StateFlow<List<NoteUi>> =
        combine(matchingNotes, _sortOrder) { notes, order -> notes.sortedBy(order).map { it.toUi(zone) } }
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

    fun deleteNote(id: Long) {
        viewModelScope.launch { dao.deleteById(id) }
    }

    companion object {
        const val MAX_TITLE_LENGTH = 100
        const val SEARCH_DEBOUNCE_MS = 300L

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
