package com.example.githubusers.ui.users

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.githubusers.data.User

@Composable
fun UsersScreen(
    modifier: Modifier = Modifier,
    vm: UsersViewModel = viewModel(),
) {
    // The screen only reads the StateFlows, it never calls the API itself
    val state by vm.state.collectAsStateWithLifecycle()
    val selection by vm.selection.collectAsStateWithLifecycle()
    val failedRetries by vm.failedRetries.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.load() }

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedButton(
            onClick = vm::loadMissingUser,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) { Text("Debug: load \"$MISSING_LOGIN\" (404)") }

        // result of the debug button: the login is not in the list, so show it here
        val sel = selection
        if (sel != null && sel.login == MISSING_LOGIN) {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(sel.login, style = MaterialTheme.typography.titleSmall)
                    DetailText(sel.detail)
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val s = state) {
                UiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                is UiState.Error -> ErrorContent(
                    message = s.message,
                    failedRetries = failedRetries,
                    onRetry = vm::retry,
                    modifier = Modifier.align(Alignment.Center),
                )

                is UiState.Success -> LazyColumn(Modifier.fillMaxSize()) {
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
    }
}

@Composable
private fun ErrorContent(
    message: String,
    failedRetries: Int,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var openedSettings by remember { mutableStateOf(false) }

    // Settings is another app and returns no result: when we are resumed after it, try again
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (openedSettings) {
            openedSettings = false
            onRetry()
        }
    }

    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
        Text("Failed retries: $failedRetries / $MAX_RETRIES", style = MaterialTheme.typography.bodySmall)

        if (failedRetries < MAX_RETRIES) {
            Button(onClick = onRetry) { Text("Retry") }
        } else {
            Button(onClick = {
                openedSettings = true
                context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            }) { Text("Open Wi-Fi settings") }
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
        is DetailState.Failed -> Text(detail.message, style = style, color = MaterialTheme.colorScheme.error)
    }
}
