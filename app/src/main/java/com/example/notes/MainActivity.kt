package com.example.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notes.data.DatabaseProvider
import com.example.notes.data.Note
import com.example.notes.ui.debug.DebugScreen
import com.example.notes.ui.debug.DebugViewModel
import com.example.notes.ui.theme.NotesTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dao = DatabaseProvider.getDatabase(applicationContext).noteDao()
        setContent {
            NotesTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    val notes by dao.observeAll().collectAsState(initial = emptyList())
                    Column(Modifier.padding(padding)) {
                        Button(onClick = {
                            lifecycleScope.launch {
                                listOf("Buy milk", "Read lecture 21", "Call mom")
                                    .forEach { dao.insert(Note(title = it, body = "body of $it")) }
                            }
                        }) { Text("Insert 3 notes") }
                        notes.forEach { Text("${it.id}. ${it.title} (${it.createdAt})") }
                        DebugScreen(viewModel { DebugViewModel(dao) })
                    }
                }
            }
        }
    }
}
