package com.example.githubusers.data

import retrofit2.HttpException
import java.io.IOException

/** Result of a network call: failure is data, not a crash. */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class HttpError(val code: Int) : ApiResult<Nothing>
    data class NetworkError(val cause: IOException) : ApiResult<Nothing>
}

/**
 * Runs a Retrofit call and turns its exceptions into ApiResult.
 * Only HttpException and IOException are caught: never Throwable,
 * that would also swallow coroutine CancellationException.
 */
suspend fun <T> safeApiCall(call: suspend () -> T): ApiResult<T> =
    try {
        ApiResult.Success(call())
    } catch (e: HttpException) {
        // the server answered 4xx / 5xx
        ApiResult.HttpError(e.code())
    } catch (e: IOException) {
        // no network, timeout, DNS error
        ApiResult.NetworkError(e)
    }

/** Text shown to the user for a failed call. */
fun ApiResult<*>.errorMessage(): String = when (this) {
    is ApiResult.NetworkError -> "No network"
    is ApiResult.HttpError -> "Server error: $code"
    is ApiResult.Success -> ""
}
