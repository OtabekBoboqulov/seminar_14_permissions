package com.example.notes.ui.users

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.notes.data.DatabaseProvider
import com.example.notes.data.users.GitHubService
import com.example.notes.data.users.User
import com.example.notes.data.users.UsersRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class UsersViewModel(private val repository: UsersRepository) : ViewModel() {
    val users: StateFlow<List<User>> = repository.users
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    fun refresh() {
        if (_loading.value) return
        viewModelScope.launch {
            _loading.value = true
            _status.value = repository.refresh().fold(
                onSuccess = { "Updated: $it users from GitHub" },
                onFailure = { "Offline, showing cached users (${it::class.simpleName}: ${it.message})" },
            )
            _loading.value = false
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val db = DatabaseProvider.getDatabase(this[APPLICATION_KEY] as Application)
                UsersViewModel(UsersRepository(GitHubService.create(), db.userDao()))
            }
        }
    }
}

@Composable
fun UsersScreen(
    modifier: Modifier = Modifier,
    vm: UsersViewModel = viewModel(factory = UsersViewModel.Factory),
) {
    val users by vm.users.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() } // the cache is shown at once, the network refreshes it
    Column(modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = vm::refresh, enabled = !loading) { Text("Refresh") }
            if (loading) CircularProgressIndicator(Modifier.padding(start = 12.dp))
        }
        Text(status, style = MaterialTheme.typography.bodySmall)
        Text("${users.size} users in Room", style = MaterialTheme.typography.titleMedium)
        LazyColumn {
            items(users, key = { it.id }) { Text("${it.id}  ${it.login}") }
        }
    }
}
