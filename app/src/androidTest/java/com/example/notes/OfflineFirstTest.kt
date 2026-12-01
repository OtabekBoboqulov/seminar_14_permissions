package com.example.notes

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.notes.data.AppDatabase
import com.example.notes.data.users.GitHubService
import com.example.notes.data.users.UsersRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.HttpException

/**
 * Q29: the repository reads Room, refresh() fills Room from Retrofit.
 * A database FILE (not in-memory) is used so a "second launch" really reopens the stored cache.
 */
@RunWith(AndroidJUnit4::class)
class OfflineFirstTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "offline-first-test"
    private lateinit var server: MockWebServer

    private val twoUsers = """
        [ {"id": 1, "login": "mojombo", "avatar_url": "https://avatars.githubusercontent.com/u/1?v=4", "type": "User"},
          {"id": 2, "login": "defunkt", "avatar_url": "https://avatars.githubusercontent.com/u/2?v=4", "type": "User"} ]
    """.trimIndent()

    @Before fun setUp() {
        context.deleteDatabase(dbName)
        server = MockWebServer().apply { start() }
    }

    @After fun tearDown() {
        runCatching { server.shutdown() }
        context.deleteDatabase(dbName)
    }

    /** One app launch = a new database instance on the same file + a new Retrofit client. */
    private fun launchApp(baseUrl: String): Pair<AppDatabase, UsersRepository> {
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName).build()
        return db to UsersRepository(GitHubService.create(baseUrl), db.userDao())
    }

    @Test
    fun firstLaunchFetches_secondLaunchOfflineShowsCache_404KeepsCache() = runTest {
        val baseUrl = server.url("/").toString()

        // 1) first launch: empty cache, refresh fetches and stores
        server.enqueue(MockResponse().setResponseCode(200).setBody(twoUsers))
        val (db1, repo1) = launchApp(baseUrl)
        assertEquals(emptyList<Any>(), repo1.users.first())
        val first = repo1.refresh()
        val afterFirst = repo1.users.first().map { it.login }
        report("Q29 launch 1: refresh", first)
        report("Q29 launch 1: users from Room", afterFirst)
        assertEquals(listOf("mojombo", "defunkt"), afterFirst)
        assertEquals("GET /users?per_page=10 HTTP/1.1", server.takeRequest().requestLine)
        db1.close()

        // 2) second launch with the server down: refresh fails, the cache is still shown
        server.shutdown()
        val (db2, repo2) = launchApp(baseUrl)
        val cachedBeforeRefresh = repo2.users.first().map { it.login }
        val offline = repo2.refresh()
        val cachedAfterRefresh = repo2.users.first().map { it.login }
        report("Q29 launch 2 (server down): users before refresh", cachedBeforeRefresh)
        report("Q29 launch 2 (server down): refresh", offline.exceptionOrNull()?.let { "${it::class.qualifiedName}: ${it.message}" })
        report("Q29 launch 2 (server down): users after refresh", cachedAfterRefresh)
        assertTrue(offline.isFailure)
        assertEquals(listOf("mojombo", "defunkt"), cachedAfterRefresh)
        db2.close()

        // 3) a refresh that gets 404 leaves the cache unchanged
        val server404 = MockWebServer().apply { start() }
        server404.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}"""))
        val (db3, repo3) = launchApp(server404.url("/").toString())
        val notFound = repo3.refresh()
        val after404 = repo3.users.first().map { it.login }
        report("Q29 launch 3 (404): refresh", notFound.exceptionOrNull()?.let { "${it::class.qualifiedName}: ${it.message}" })
        report("Q29 launch 3 (404): users after refresh", after404)
        assertTrue(notFound.exceptionOrNull() is HttpException)
        assertEquals(404, (notFound.exceptionOrNull() as HttpException).code())
        assertEquals(listOf("mojombo", "defunkt"), after404)
        db3.close()
        server404.shutdown()
    }

    @Test
    fun refreshReplacesTheWholeTable() = runTest {
        val baseUrl = server.url("/").toString()
        server.enqueue(MockResponse().setBody(twoUsers))
        server.enqueue(MockResponse().setBody("""[ {"id": 3, "login": "pjhyett", "avatar_url": null} ]"""))
        val (db, repo) = launchApp(baseUrl)
        repo.refresh()
        repo.refresh()
        val users = repo.users.first().map { it.login }
        report("Q29 after two refreshes", users)
        assertEquals(listOf("pjhyett"), users) // old rows removed, not merged
        db.close()
    }
}
