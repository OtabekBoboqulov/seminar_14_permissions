package com.example.notes.data.users

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Q29: the on-device copy of a GitHub user. [position] keeps the server's order. */
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: Long,
    val login: String,
    val avatarUrl: String?,
    val position: Int,
)

/** What the UI shows (no Room, no Gson annotations). */
data class User(val id: Long, val login: String, val avatarUrl: String?)

fun UserEntity.toUser() = User(id, login, avatarUrl)
fun GitHubUserDto.toEntity(position: Int) = UserEntity(id, login, avatarUrl, position)

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY position")
    fun observeAll(): Flow<List<UserEntity>>

    @Query("DELETE FROM users")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(users: List<UserEntity>)

    /** Old cache out, new cache in, as ONE transaction: observers never see an empty table. */
    @Transaction
    suspend fun replaceAll(users: List<UserEntity>) {
        deleteAll()
        insertAll(users)
    }
}
