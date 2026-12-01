package com.example.notes.ui.notebooks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun NotebooksRoute(
    modifier: Modifier = Modifier,
    vm: NotebooksViewModel = viewModel(factory = NotebooksViewModel.Factory),
) {
    val notebooks by vm.notebooks.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    Column(modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(name, { name = it }, Modifier.weight(1f), label = { Text("New notebook") }, singleLine = true)
            Button(onClick = { vm.addNotebook(name); name = "" }, Modifier.padding(start = 8.dp)) { Text("Add") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            items(notebooks, key = { it.notebook.id }) { item ->
                var noteTitle by rememberSaveable(item.notebook.id) { mutableStateOf("") }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${item.notebook.name} (${item.notes.size})",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { vm.deleteNotebook(item.notebook.id) }) { Text("Delete notebook") }
                        }
                        item.notes.forEach { Text("• ${it.title}") }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(noteTitle, { noteTitle = it }, Modifier.weight(1f), label = { Text("Note") }, singleLine = true)
                            TextButton(onClick = { vm.addNote(item.notebook.id, noteTitle); noteTitle = "" }) { Text("Add note") }
                        }
                    }
                }
            }
        }
    }
}
