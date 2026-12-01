package com.example.githubusers.ui.users

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.githubusers.data.ApiInstance
import com.example.githubusers.data.GitHubService
import com.example.githubusers.data.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

/** GitHub allows 60 requests per hour per IP and the class shares Wi-Fi. */
const val PER_PAGE = 5

/** Details of the login the user tapped, loaded with GET /users/{login}. */
sealed interface DetailState {
    data object Loading : DetailState
    data class Loaded(val user: User) : DetailState
}

data class Selection(val login: String, val detail: DetailState)

class UsersViewModel(
    // default value gives a no-arg constructor, so viewModel() can create it
    private val service: GitHubService = ApiInstance.createService(GitHubService::class.java),
) : ViewModel() {

    private val _state = MutableStateFlow<UiState>(UiState.Loading)
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _selection = MutableStateFlow<Selection?>(null)
    val selection: StateFlow<Selection?> = _selection.asStateFlow()

    fun load() {
        if (_state.value is UiState.Success) return // already loaded (e.g. after rotation)
        _state.value = UiState.Loading
        viewModelScope.launch {
            _state.value = try {
                UiState.Success(service.users(perPage = PER_PAGE))
            } catch (e: IOException) {
                UiState.Error(e.message ?: "Network error")
            }
        }
    }

    fun select(login: String) {
        // tap the same login again -> collapse
        if (_selection.value?.login == login) {
            _selection.value = null
            return
        }
        _selection.value = Selection(login, DetailState.Loading)
        viewModelScope.launch {
            val user = service.user(login)
            _selection.value = Selection(login, DetailState.Loaded(user))
        }
    }
}
