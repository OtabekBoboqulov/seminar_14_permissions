package com.example.githubusers.ui.users

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.githubusers.data.User

@Composable
fun UsersScreen(
    modifier: Modifier = Modifier,
    vm: UsersViewModel = viewModel(),
) {
    // The screen only reads the StateFlow, it never calls the API itself
    val users by vm.users.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.load() }

    LazyColumn(modifier = modifier) {
        items(users, key = { it.id }) { user ->
            UserRow(user)
            HorizontalDivider()
        }
    }
}

@Composable
private fun UserRow(user: User) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Text(user.login, style = MaterialTheme.typography.titleMedium)
    }
}
