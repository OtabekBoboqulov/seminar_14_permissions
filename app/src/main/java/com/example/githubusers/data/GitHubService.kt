package com.example.githubusers.data

import retrofit2.http.GET
import retrofit2.http.Path

interface GitHubService {

    // Leading "/" = absolute path on the host: https://api.github.com/users
    @GET("/users")
    suspend fun users(): List<User>

    @GET("/users/{login}")
    suspend fun user(
        @Path("login") login: String,
    ): User
}
