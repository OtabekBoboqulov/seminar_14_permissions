package com.example.notes.data.users

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Q29: offline-first. The UI always reads Room ([users]); the network only refreshes Room.
 * If the refresh fails (no network, server down, 404...), the cache stays exactly as it was.
 */
class UsersRepository(
    private val api: GitHubService,
    private val dao: UserDao,
) {
    val users: Flow<List<User>> = dao.observeAll().map { list -> list.map { it.toUser() } }

    /** Returns the number of users stored, or the failure. Never throws (except cancellation). */
    suspend fun refresh(): Result<Int> = try {
        val fresh = api.users()
        dao.replaceAll(fresh.mapIndexed { i, dto -> dto.toEntity(position = i) })
        Result.success(fresh.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) { // IOException (offline, server down) or HttpException (404, 500...)
        Result.failure(e)
    }
}
