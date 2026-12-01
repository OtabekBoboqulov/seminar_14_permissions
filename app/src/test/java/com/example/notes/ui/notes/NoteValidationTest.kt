package com.example.notes.ui.notes

import com.example.notes.data.NoteRepository
import com.example.notes.FakeNoteDao
import com.example.notes.MainDispatcherRule
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Q12: the three validation rules, no Android, no database. */
class NoteValidationTest {
    @get:Rule val main = MainDispatcherRule()

    private val dao = FakeNoteDao()
    // lazy: must be created after the rule has called Dispatchers.setMain
    private val vm by lazy { NoteViewModel(NoteRepository(dao)) }

    @Test
    fun blankTitlesAreRejected() = runTest(main.dispatcher) {
        for (blank in listOf("", "   ", "\t\n")) {
            assertFalse(vm.addNote(blank))
            assertEquals("Title must not be blank", vm.error.value)
        }
        advanceUntilIdle()
        assertTrue(dao.table.value.isEmpty())
    }

    @Test
    fun titlesAreTrimmed() = runTest(main.dispatcher) {
        assertTrue(vm.addNote("   Buy milk  "))
        advanceUntilIdle()
        assertEquals(listOf("Buy milk"), dao.table.value.map { it.title })
        assertNull(vm.error.value)
    }

    @Test
    fun maximumLengthIs100() = runTest(main.dispatcher) {
        assertTrue(vm.addNote("a".repeat(100)))
        assertTrue(vm.addNote("  " + "b".repeat(100) + "  ")) // 100 after trimming
        assertFalse(vm.addNote("c".repeat(101)))
        assertEquals("Title is longer than 100 characters", vm.error.value)
        advanceUntilIdle()
        assertEquals(2, dao.table.value.size)
    }
}
