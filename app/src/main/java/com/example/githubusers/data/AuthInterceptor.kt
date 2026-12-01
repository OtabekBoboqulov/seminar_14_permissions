package com.example.githubusers.data

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds the Authorization header to every request, so no function
 * of GitHubService needs a token parameter.
 *
 * Optional part of the lab: the token is FAKE. GitHub answers 401 to a
 * wrong token, so this is turned off by default (ApiInstance.USE_FAKE_AUTH).
 */
class AuthInterceptor(private val token: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .addHeader("Authorization", "Bearer $token")
            .build()
        return chain.proceed(request)
    }
}
