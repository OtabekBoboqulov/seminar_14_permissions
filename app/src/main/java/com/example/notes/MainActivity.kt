package com.example.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notes.data.DatabaseProvider
import com.example.notes.ui.debug.DebugScreen
import com.example.notes.ui.debug.DebugViewModel
import com.example.notes.ui.notebooks.NotebooksRoute
import com.example.notes.ui.notes.NoteRoute
import com.example.notes.ui.notes.NoteRouteByHand
import com.example.notes.ui.tags.TagsDebugScreen
import com.example.notes.ui.users.UsersScreen
import com.example.notes.ui.theme.NotesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Q11 demo switch: start with --ez vm_by_hand true to see the wrong way
        val byHand = intent.getBooleanExtra(EXTRA_VM_BY_HAND, false)
        val startTab = intent.getIntExtra(EXTRA_TAB, 0)
        setContent {
            NotesTheme {
                var tab by rememberSaveable { mutableIntStateOf(startTab) }
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    Column(Modifier.padding(padding)) {
                        PrimaryScrollableTabRow(selectedTabIndex = tab) {
                            TABS.forEachIndexed { i, title ->
                                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
                            }
                        }
                        when (TABS[tab]) {
                            "Notes" -> if (byHand) NoteRouteByHand() else NoteRoute()
                            "Notebooks" -> NotebooksRoute()
                            "Tags" -> TagsDebugScreen()
                            "Users" -> UsersScreen()
                            "Debug" -> {
                                val dao = DatabaseProvider.getDatabase(applicationContext).noteDao()
                                DebugScreen(viewModel { DebugViewModel(dao) })
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_VM_BY_HAND = "vm_by_hand"
        const val EXTRA_TAB = "tab"
        val TABS = listOf("Notes", "Notebooks", "Tags", "Users", "Debug")
    }
}
