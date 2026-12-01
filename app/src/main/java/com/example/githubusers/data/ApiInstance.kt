package com.example.githubusers.data

import com.example.githubusers.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** The only place in the app where Retrofit is configured. Built once, reused everywhere. */
object ApiInstance {
    // must end with "/", otherwise build() throws IllegalArgumentException
    private const val BASE_URL = "https://api.github.com/"

    /** Optional part of task 9: set to true to see the Authorization header in Logcat. */
    private const val USE_FAKE_AUTH = false

    // debug -> BASIC (method, URL, status, time); release -> NONE (nothing is logged)
    // with the fake token -> HEADERS, so the Authorization header is visible
    private val logging = HttpLoggingInterceptor().apply {
        level = when {
            !BuildConfig.DEBUG -> HttpLoggingInterceptor.Level.NONE
            USE_FAKE_AUTH -> HttpLoggingInterceptor.Level.HEADERS
            else -> HttpLoggingInterceptor.Level.BASIC
        }
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .apply {
                if (USE_FAKE_AUTH) addInterceptor(AuthInterceptor("fake-token-123"))
                // check first, so logging is never added twice
                if (!interceptors().contains(logging)) addInterceptor(logging)
            }
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    fun <T> createService(service: Class<T>): T = retrofit.create(service)
}
