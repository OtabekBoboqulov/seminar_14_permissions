package com.example.notes.ui.notes

import com.example.notes.data.NoteRepository
import com.example.notes.FakeNoteDao
import com.example.notes.MainDispatcherRule
import com.example.notes.data.Note
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.ZoneOffset

/** Q15: three orderings, five notes, two of them with the same title. */
class SortOrderTest {
    @get:Rule val main = MainDispatcherRule()

    private val five = listOf(
        Note(id = 1, title = "banana", body = "yellow\nsecond line", createdAt = 1_000),
        Note(id = 2, title = "Apple", body = "old apple", createdAt = 2_000),
        Note(id = 3, title = "cherry", body = "", createdAt = 3_000, pinned = true),
        Note(id = 4, title = "Apple", body = "new apple", createdAt = 4_000),
        Note(id = 5, title = "date", body = "x".repeat(60), createdAt = 5_000, pinned = true),
    )
    private val dao = FakeNoteDao(five)
    private val vm by lazy { NoteViewModel(NoteRepository(dao), searchDebounceMs = 0, zone = ZoneOffset.UTC) }

    private fun kotlinx.coroutines.test.TestScope.idsFor(order: SortOrder): List<Long> {
        vm.onSortOrderChange(order)
        advanceUntilIdle()
        return vm.notes.value.map { it.id }
    }

    @Test
    fun threeOrderings() = runTest(main.dispatcher) {
        backgroundScope.launchCollect(vm)
        assertEquals(listOf(5L, 4, 3, 2, 1), idsFor(SortOrder.NewestFirst))
        // case-insensitive A..Z; the two "Apple" notes: newer (4) before older (2)
        assertEquals(listOf(4L, 2, 1, 3, 5), idsFor(SortOrder.ByTitle))
        // pinned (5, 3) first, each group newest first
        assertEquals(listOf(5L, 3, 4, 2, 1), idsFor(SortOrder.PinnedFirst))
    }

    @Test
    fun mapsToUiModel() = runTest(main.dispatcher) {
        backgroundScope.launchCollect(vm)
        advanceUntilIdle()
        val ui = vm.notes.value.associateBy { it.id }
        assertEquals(NoteUi(1, "banana", "yellow", "1 Jan 1970, 00:00", pinned = false), ui[1])
        assertEquals(PREVIEW_LENGTH, ui[5]!!.preview.length)
        assertEquals("", ui[3]!!.preview)
    }

    private fun CoroutineScope.launchCollect(vm: NoteViewModel) {
        launch { vm.notes.collect { } } // a subscriber, so WhileSubscribed starts the upstream
    }
}
