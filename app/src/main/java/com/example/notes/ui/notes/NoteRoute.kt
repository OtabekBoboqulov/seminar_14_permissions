package com.example.notes.ui.notes

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notes.data.DatabaseProvider
import com.example.notes.data.NoteRepository

/** Q11, the WRONG way: the ViewModel is a plain object remembered by the composition. */
@Composable
fun NoteRouteByHand(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val vm = remember { NoteViewModel(NoteRepository(DatabaseProvider.getDatabase(context).noteDao())) }
    NoteList(vm, "by hand", modifier)
}

/** Q11, the RIGHT way: the ViewModelStore owns it, so it survives rotation. */
@Composable
fun NoteRoute(
    modifier: Modifier = Modifier,
    vm: NoteViewModel = viewModel(factory = NoteViewModel.Factory),
) {
    NoteList(vm, "factory", modifier)
}

@Composable
private fun NoteList(vm: NoteViewModel, mode: String, modifier: Modifier) {
    Log.i("SEMINAR", "Q11 [$mode] screen uses NoteViewModel hashCode=${vm.hashCode()}")
    val notes by vm.notes.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val sortOrder by vm.sortOrder.collectAsStateWithLifecycle()
    NoteScreen(
        notes = notes,
        query = query,
        onQueryChange = vm::onQueryChange,
        sortOrder = sortOrder,
        onSortOrderChange = vm::onSortOrderChange,
        error = error,
        onAdd = vm::addNote,
        onDelete = vm::deleteNote,
        modifier = modifier,
    )
}
