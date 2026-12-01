package com.example.notes.ui.debug

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun DebugScreen(vm: DebugViewModel, modifier: Modifier = Modifier) {
    val message by vm.message.collectAsStateWithLifecycle()
    Column(modifier.padding(16.dp)) {
        Button(onClick = { vm.blockingFromClick() }) { Text("Blocking query on main") }
        Button(onClick = { vm.suspendFromViewModelScope() }) { Text("Suspend query in viewModelScope") }
        Text(message)
    }
}
