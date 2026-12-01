package com.example.githubusers.data

import com.google.gson.annotations.SerializedName
import com.squareup.moshi.Json

/**
 * Subset of one item of GET /users.
 *
 * Only the keys we need are declared. Keys that are not here
 * ("html_url", "type", ...) are simply ignored by Gson, no crash.
 */
data class User(
    val login: String,
    val id: Long,
    // JSON key is snake_case, Kotlin property is camelCase
    @SerializedName("avatar_url") // Gson
    @Json(name = "avatar_url") // Moshi (optional converter)
    val avatarUrl: String?, // nullable: a typo in the key gives null, not a crash
)
