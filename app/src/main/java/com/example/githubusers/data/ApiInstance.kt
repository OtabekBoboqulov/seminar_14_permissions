package com.example.githubusers.data

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** The only place in the app where Retrofit is configured. Built once, reused everywhere. */
object ApiInstance {
    // must end with "/", otherwise build() throws IllegalArgumentException
    private const val BASE_URL = "https://api.github.com/"

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    fun <T> createService(service: Class<T>): T = retrofit.create(service)
}
