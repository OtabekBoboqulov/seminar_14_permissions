package com.example.notes.ui.notes

import com.example.notes.data.Note
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the screen needs, nothing more. The composable never sees the entity (slide 26). */
data class NoteUi(
    val id: Long,
    val title: String,
    val preview: String,
    val dateText: String,
    val pinned: Boolean,
)

/** Q15: the ordering is a UI concern, not four DAO functions. */
sealed interface SortOrder {
    val label: String

    data object NewestFirst : SortOrder { override val label = "Date" }
    data object ByTitle : SortOrder { override val label = "Title" }
    data object PinnedFirst : SortOrder { override val label = "Pinned" }

    companion object { val all = listOf(NewestFirst, ByTitle, PinnedFirst) }
}

private val newest = compareByDescending<Note> { it.createdAt }.thenByDescending { it.id }

/** Sorts with a deterministic tie-breaker (newest, then id), so equal titles keep a stable order. */
fun List<Note>.sortedBy(order: SortOrder): List<Note> = when (order) {
    SortOrder.NewestFirst -> sortedWith(newest)
    SortOrder.ByTitle -> sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { n: Note -> n.title }.then(newest))
    SortOrder.PinnedFirst -> sortedWith(compareByDescending<Note> { it.pinned }.then(newest))
}

private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)

fun Note.toUi(zone: ZoneId = ZoneId.systemDefault()): NoteUi = NoteUi(
    id = id,
    title = title,
    preview = body.lineSequence().firstOrNull().orEmpty().take(PREVIEW_LENGTH),
    dateText = dateFormat.format(Instant.ofEpochMilli(createdAt).atZone(zone)),
    pinned = pinned,
)

const val PREVIEW_LENGTH = 40
