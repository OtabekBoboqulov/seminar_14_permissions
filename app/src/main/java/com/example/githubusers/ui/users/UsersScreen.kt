package com.example.githubusers.ui.users

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
    val state by vm.state.collectAsStateWithLifecycle()
    val selection by vm.selection.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.load() }

    when (val s = state) {
        UiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        is UiState.Error -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(s.message, color = MaterialTheme.colorScheme.error)
        }

        is UiState.Success -> LazyColumn(modifier = modifier.fillMaxSize()) {
            items(s.users, key = { it.id }) { user ->
                UserRow(
                    user = user,
                    detail = selection?.takeIf { it.login == user.login }?.detail,
                    onClick = { vm.select(user.login) },
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun UserRow(user: User, detail: DetailState?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Text(user.login, style = MaterialTheme.typography.titleMedium)
        if (detail != null) DetailText(detail)
    }
}

@Composable
fun DetailText(detail: DetailState) {
    val style = MaterialTheme.typography.bodySmall
    when (detail) {
        DetailState.Loading -> Text("Loading...", style = style)
        is DetailState.Loaded -> {
            // string templates print "null" if the JSON key was misspelled
            Text("id = ${detail.user.id}", style = style)
            Text("avatarUrl = ${detail.user.avatarUrl}", style = style)
        }
    }
}
