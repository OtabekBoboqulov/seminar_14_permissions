package com.example.githubusers.ui.users

import com.example.githubusers.data.User

/** State of the users list. The screen draws exactly one of these. */
sealed interface UiState {
    data object Loading : UiState
    data class Success(val users: List<User>) : UiState
    data class Error(val message: String) : UiState
}
