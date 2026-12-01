package com.example.githubusers.ui.users

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.githubusers.data.ApiInstance
import com.example.githubusers.data.ApiResult
import com.example.githubusers.data.GitHubService
import com.example.githubusers.data.User
import com.example.githubusers.data.errorMessage
import com.example.githubusers.data.safeApiCall
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** GitHub allows 60 requests per hour per IP and the class shares Wi-Fi. */
const val PER_PAGE = 5

/** After this many failed retries the Retry button is replaced by "Open Wi-Fi settings". */
const val MAX_RETRIES = 3

/** Debug button: a login that does not exist, GitHub answers 404. */
const val MISSING_LOGIN = "no-such-login-xyz"

/** Details of the login the user tapped, loaded with GET /users/{login}. */
sealed interface DetailState {
    data object Loading : DetailState
    data class Loaded(val user: User) : DetailState
    data class Failed(val message: String) : DetailState
}

data class Selection(val login: String, val detail: DetailState)

class UsersViewModel(
    // default value gives a no-arg constructor, so viewModel() can create it
    private val service: GitHubService = ApiInstance.createService(GitHubService::class.java),
) : ViewModel() {

    private val _state = MutableStateFlow<UiState>(UiState.Loading)
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** n = how many times Retry failed in a row. Reset to 0 when the list loads. */
    private val _failedRetries = MutableStateFlow(0)
    val failedRetries: StateFlow<Int> = _failedRetries.asStateFlow()

    private val _selection = MutableStateFlow<Selection?>(null)
    val selection: StateFlow<Selection?> = _selection.asStateFlow()

    /** Called once by LaunchedEffect when the screen opens. */
    fun load() {
        if (_state.value is UiState.Success) return // already loaded (e.g. after rotation)
        fetchUsers(isRetry = false)
    }

    /** Retry button, and the automatic retry after coming back from Wi-Fi settings. */
    fun retry() = fetchUsers(isRetry = true)

    private fun fetchUsers(isRetry: Boolean) {
        _state.value = UiState.Loading
        viewModelScope.launch {
            val result = safeApiCall { service.users(perPage = PER_PAGE) }
            _state.value = when (result) {
                is ApiResult.Success -> {
                    _failedRetries.value = 0
                    UiState.Success(result.data)
                }

                is ApiResult.NetworkError, is ApiResult.HttpError -> {
                    if (isRetry) _failedRetries.update { it + 1 }
                    UiState.Error(result.errorMessage())
                }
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
            val detail = when (val result = safeApiCall { service.user(login) }) {
                is ApiResult.Success -> DetailState.Loaded(result.data)
                else -> DetailState.Failed(result.errorMessage())
            }
            // ignore the answer if the user selected another login meanwhile
            if (_selection.value?.login == login) {
                _selection.value = Selection(login, detail)
            }
        }
    }

    /** Debug button: GET /users/no-such-login-xyz -> HttpError(404). */
    fun loadMissingUser() {
        _selection.value = null
        select(MISSING_LOGIN)
    }
}
