package com.example.githubusers.data

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Checks for tasks 2 and 10 that do not need the network. */
class ParsingTest {

    // shortened copy of a real GET /users response
    private val json = """
        [
          {"login": "mojombo", "id": 1, "avatar_url": "https://avatars.githubusercontent.com/u/1",
           "html_url": "https://github.com/mojombo", "type": "User"},
          {"login": "defunkt", "id": 2, "avatar_url": "https://avatars.githubusercontent.com/u/2",
           "html_url": "https://github.com/defunkt", "type": "User"}
        ]
    """.trimIndent()

    @Test
    fun avatar_url_maps_to_avatarUrl_and_extra_keys_are_ignored() {
        val users: List<User> = Gson().fromJson(json, object : TypeToken<List<User>>() {}.type)
        assertEquals(2, users.size)
        assertEquals("mojombo", users[0].login)
        assertEquals(1L, users[0].id)
        assertEquals("https://avatars.githubusercontent.com/u/1", users[0].avatarUrl)
    }

    private data class TypoUser(
        val login: String,
        @SerializedName("avatar_urll") val avatarUrl: String?,
    )

    @Test
    fun misspelled_key_gives_null_not_a_crash() {
        val users: List<TypoUser> = Gson().fromJson(json, object : TypeToken<List<TypoUser>>() {}.type)
        assertEquals("mojombo", users[0].login)
        assertNull(users[0].avatarUrl)
    }

    @Test
    fun safeApiCall_turns_exceptions_into_results() = runBlocking {
        assertEquals(ApiResult.Success("octocat"), safeApiCall { "octocat" })

        val notFound = Response.error<String>(404, "{}".toResponseBody())
        val http = safeApiCall<String> { throw HttpException(notFound) }
        assertEquals(ApiResult.HttpError(404), http)
        assertEquals("Server error: 404", http.errorMessage())

        val net = safeApiCall<String> { throw IOException("no network") }
        assertTrue(net is ApiResult.NetworkError)
        assertEquals("No network", net.errorMessage())
    }
}
