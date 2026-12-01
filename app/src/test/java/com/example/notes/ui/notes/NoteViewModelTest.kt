package com.example.notes.ui.notes

import com.example.notes.FakeNoteDao
import com.example.notes.data.Note
import com.example.notes.data.NoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneOffset

/**
 * Q28: ViewModel + repository on the JVM. FakeNoteDao replaces Room, StandardTestDispatcher
 * replaces Dispatchers.Main. Runs with ./gradlew test, no device.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NoteViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var dao: FakeNoteDao
    private lateinit var vm: NoteViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher) // before the ViewModel exists, so viewModelScope uses it
        dao = FakeNoteDao(
            listOf(
                Note(id = 1, title = "Old note", createdAt = 1_000),
                Note(id = 2, title = "New note", createdAt = 2_000),
            )
        )
        vm = NoteViewModel(NoteRepository(dao), searchDebounceMs = 300, zone = ZoneOffset.UTC)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** The screen collects notes; without a subscriber WhileSubscribed never starts. */
    private fun TestScope.subscribe() = backgroundScope.launch { vm.notes.collect { } }

    @Test
    fun loading_startsEmptyThenShowsStoredNotes() = runTest(dispatcher) {
        assertEquals(emptyList<NoteUi>(), vm.notes.value) // initial value of stateIn
        subscribe()
        advanceUntilIdle()
        assertEquals(listOf("New note", "Old note"), vm.notes.value.map { it.title })
    }

    @Test
    fun adding_insertsAndTheListUpdates() = runTest(dispatcher) {
        subscribe()
        advanceUntilIdle()
        assertTrue(vm.addNote("  Third  "))
        advanceUntilIdle()
        assertEquals(3, dao.table.value.size)
        assertTrue("Third" in vm.notes.value.map { it.title })
    }

    @Test
    fun deleting_removesFromTheList() = runTest(dispatcher) {
        subscribe()
        advanceUntilIdle()
        vm.deleteNote(1)
        advanceUntilIdle()
        assertEquals(listOf("New note"), vm.notes.value.map { it.title })
    }

    @Test
    fun validation_rejectsBlankAndTooLong_acceptsTrimmed() = runTest(dispatcher) {
        assertFalse(vm.addNote("   "))
        assertEquals("Title must not be blank", vm.error.value)
        assertFalse(vm.addNote("x".repeat(101)))
        assertEquals("Title is longer than 100 characters", vm.error.value)
        assertTrue(vm.addNote("  ok  "))
        assertEquals(null, vm.error.value)
        advanceUntilIdle()
        assertEquals(3, dao.table.value.size)
        assertEquals("ok", dao.table.value.last().title)
    }

    @Test
    fun search_isDebounced_andFilters() = runTest(dispatcher) {
        subscribe()
        advanceUntilIdle()
        vm.onQueryChange("New")
        dispatcher.scheduler.advanceTimeBy(299)
        assertEquals(2, vm.notes.value.size) // still the old list: 300 ms not over yet
        advanceUntilIdle()
        assertEquals(listOf("New note"), vm.notes.value.map { it.title })
    }
}
