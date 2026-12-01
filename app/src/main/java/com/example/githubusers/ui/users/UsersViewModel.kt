package com.example.githubusers.ui.users

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.githubusers.data.GitHubService
import com.example.githubusers.data.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** GitHub allows 60 requests per hour per IP and the class shares Wi-Fi. */
const val PER_PAGE = 5

/** Details of the login the user tapped, loaded with GET /users/{login}. */
sealed interface DetailState {
    data object Loading : DetailState
    data class Loaded(val user: User) : DetailState
}

data class Selection(val login: String, val detail: DetailState)

class UsersViewModel : ViewModel() {

    // baseUrl must end with "/", otherwise build() throws IllegalArgumentException
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private val service: GitHubService = retrofit.create(GitHubService::class.java)

    private val _users = MutableStateFlow<List<User>>(emptyList())
    val users: StateFlow<List<User>> = _users.asStateFlow()

    private val _selection = MutableStateFlow<Selection?>(null)
    val selection: StateFlow<Selection?> = _selection.asStateFlow()

    fun load() {
        if (_users.value.isNotEmpty()) return // already loaded (e.g. after rotation)
        viewModelScope.launch {
            _users.value = service.users(perPage = PER_PAGE)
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
