package com.example.notes.ui.debug

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.notes.data.NoteDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Q8: proves the main-thread rule. */
class DebugViewModel(private val dao: NoteDao) : ViewModel() {
    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message

    /** WRONG on purpose: a blocking query called straight from onClick (main thread). */
    fun blockingFromClick() {
        _message.value = try {
            val notes = dao.getAllBlocking()
            "blocking query returned ${notes.size} notes on ${Thread.currentThread().name}"
        } catch (e: IllegalStateException) {
            Log.e(TAG, "blocking query on main thread", e)
            "${e::class.qualifiedName}: ${e.message}"
        }
    }

    /** RIGHT: suspend DAO function launched on the main dispatcher. Room switches threads itself. */
    fun suspendFromViewModelScope() {
        viewModelScope.launch {
            val before = Thread.currentThread().name
            val notes = dao.getAll()
            val after = Thread.currentThread().name
            _message.value = "suspend getAll() -> ${notes.size} notes, launched on '$before', resumed on '$after'"
            Log.i(TAG, _message.value)
        }
    }

    companion object { const val TAG = "SEMINAR" }
}
