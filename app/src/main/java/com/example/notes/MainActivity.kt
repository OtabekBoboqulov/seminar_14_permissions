package com.example.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notes.data.DatabaseProvider
import com.example.notes.ui.debug.DebugScreen
import com.example.notes.ui.debug.DebugViewModel
import com.example.notes.ui.notes.NoteRoute
import com.example.notes.ui.notes.NoteRouteByHand
import com.example.notes.ui.theme.NotesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Q11 demo switch: start with --ez vm_by_hand true to see the wrong way
        val byHand = intent.getBooleanExtra(EXTRA_VM_BY_HAND, false)
        setContent {
            NotesTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    Column(Modifier.padding(padding)) {
                        if (byHand) NoteRouteByHand() else NoteRoute()
                        val dao = DatabaseProvider.getDatabase(applicationContext).noteDao()
                        DebugScreen(viewModel { DebugViewModel(dao) })
                    }
                }
            }
        }
    }

    companion object { const val EXTRA_VM_BY_HAND = "vm_by_hand" }
}
