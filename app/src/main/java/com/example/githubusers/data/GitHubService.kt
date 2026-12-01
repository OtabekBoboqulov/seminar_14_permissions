package com.example.githubusers.data

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface GitHubService {

    // Leading "/" = absolute path on the host: https://api.github.com/users?per_page=5
    @GET("/users")
    suspend fun users(
        @Query("per_page") perPage: Int,
    ): List<User>

    // {login} is replaced by the @Path value: https://api.github.com/users/mojombo
    @GET("/users/{login}")
    suspend fun user(
        @Path("login") login: String,
    ): User
}
