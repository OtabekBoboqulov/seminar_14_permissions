package com.example.notes.data

import androidx.room.TypeConverter
import kotlinx.serialization.json.Json
import java.time.Instant

/** Room stores primitives, String and ByteArray. These map everything else (slide 22). */
class Converters {
    // Instant <-> epoch millis
    @TypeConverter
    fun instantToLong(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun longToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    // List<String> <-> JSON array. JSON escapes commas and quotes, joinToString(",") does not.
    @TypeConverter
    fun tagsToJson(tags: List<String>): String = Json.encodeToString(tags)

    @TypeConverter
    fun jsonToTags(json: String): List<String> = Json.decodeFromString(json)

    // Enum <-> its name. The name survives reordering of the constants, the ordinal does not.
    @TypeConverter
    fun priorityToString(priority: Priority): String = priority.name

    @TypeConverter
    fun stringToPriority(name: String): Priority = Priority.valueOf(name)
}
