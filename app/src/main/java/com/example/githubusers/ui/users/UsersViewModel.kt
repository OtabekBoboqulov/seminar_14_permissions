package com.example.githubusers.ui.users

import androidx.lifecycle.ViewModel
import com.example.githubusers.data.GitHubService
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class UsersViewModel : ViewModel() {

    // baseUrl must end with "/", otherwise build() throws IllegalArgumentException
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val service: GitHubService = retrofit.create(GitHubService::class.java)
}
