package com.example.notes.ui.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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

/** Stateless screen (slide 18): it only reads UI state and calls back. No entity, no DAO. */
@Composable
fun NoteScreen(
    notes: List<NoteUi>,
    query: String,
    onQueryChange: (String) -> Unit,
    sortOrder: SortOrder,
    onSortOrderChange: (SortOrder) -> Unit,
    error: String?,
    onAdd: (String) -> Boolean,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(modifier.padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Search") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SortOrder.all.forEach { order ->
                FilterChip(
                    selected = order == sortOrder,
                    onClick = { onSortOrderChange(order) },
                    label = { Text(order.label) },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("New note") },
                isError = error != null,
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { if (onAdd(text)) text = "" }, Modifier.padding(start = 8.dp)) {
                Text("Add")
            }
        }
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(notes, key = { it.id }) { note ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text((if (note.pinned) "📌 " else "") + note.title, style = MaterialTheme.typography.bodyLarge)
                        if (note.preview.isNotEmpty()) Text(note.preview, style = MaterialTheme.typography.bodySmall)
                        Text(note.dateText, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { onDelete(note.id) }) { Text("Delete") }
                }
            }
        }
    }
}
