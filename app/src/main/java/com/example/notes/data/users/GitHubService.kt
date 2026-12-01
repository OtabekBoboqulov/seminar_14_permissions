package com.example.notes.data.users

import com.google.gson.annotations.SerializedName
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

/** Network model, exactly what GitHub sends (lecture 20). */
data class GitHubUserDto(
    val id: Long,
    val login: String,
    @SerializedName("avatar_url") val avatarUrl: String?,
)

interface GitHubService {
    @GET("users")
    suspend fun users(@Query("per_page") perPage: Int = 10): List<GitHubUserDto>

    companion object {
        const val BASE_URL = "https://api.github.com/"

        fun create(baseUrl: String = BASE_URL): GitHubService = Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GitHubService::class.java)
    }
}
