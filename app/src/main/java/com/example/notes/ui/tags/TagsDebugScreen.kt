package com.example.notes.ui.tags

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.withTransaction
import com.example.notes.data.AppDatabase
import com.example.notes.data.DatabaseProvider
import com.example.notes.data.Note
import com.example.notes.data.NoteTagCrossRef
import com.example.notes.data.Tag
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Q20 debug screen: the many-to-many relation read in both directions. */
class TagsDebugViewModel(private val db: AppDatabase) : ViewModel() {
    private val dao = db.tagDao()
    val notesWithTags = dao.observeNotesWithTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val tagsWithNotes = dao.observeTagsWithNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Two notes, three tags, several combinations. */
    fun seed() {
        viewModelScope.launch {
            db.withTransaction {
                val n = System.currentTimeMillis() % 1000
                val a = db.noteDao().insert(Note(title = "Exam plan $n"))
                val b = db.noteDao().insert(Note(title = "Shopping $n"))
                val work = dao.insert(Tag(name = "work $n"))
                val urgent = dao.insert(Tag(name = "urgent $n"))
                val home = dao.insert(Tag(name = "home $n"))
                listOf(a to work, a to urgent, b to urgent, b to home)
                    .forEach { (note, tag) -> dao.addTag(NoteTagCrossRef(note, tag)) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { TagsDebugViewModel(DatabaseProvider.getDatabase(this[APPLICATION_KEY] as Application)) }
        }
    }
}

@Composable
fun TagsDebugScreen(
    modifier: Modifier = Modifier,
    vm: TagsDebugViewModel = viewModel(factory = TagsDebugViewModel.Factory),
) {
    val notes by vm.notesWithTags.collectAsStateWithLifecycle()
    val tags by vm.tagsWithNotes.collectAsStateWithLifecycle()
    Column(modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
        Button(onClick = vm::seed) { Text("Seed 2 notes + 3 tags") }
        Text("Tags of each note", style = MaterialTheme.typography.titleMedium)
        notes.forEach { Text("${it.note.title} → ${it.tags.joinToString { t -> t.name }.ifEmpty { "–" }}") }
        Text("Notes of each tag", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        tags.forEach { Text("${it.tag.name} → ${it.notes.joinToString { n -> n.title }.ifEmpty { "–" }}") }
    }
}
