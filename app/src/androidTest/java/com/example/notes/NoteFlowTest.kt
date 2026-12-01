package com.example.notes

import app.cash.turbine.test
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import com.example.notes.data.Tag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Q27: re-emission of Room's Flow, tested with Turbine. */
@RunWith(AndroidJUnit4::class)
class NoteFlowTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = inMemoryDb() }
    @After fun tearDown() = db.close()

    /** Room's invalidation is asynchronous: give it real time (runTest's delay is virtual). */
    private suspend fun realPause(ms: Long = 500) = withContext(Dispatchers.Default) { delay(ms) }

    @Test
    fun emitsEmptyListThenTheInsertedNote() = runTest {
        db.noteDao().observeAll().test {
            assertEquals(emptyList<Note>(), awaitItem())
            db.noteDao().insert(Note(title = "Buy milk"))
            assertEquals(listOf("Buy milk"), awaitItem().map { it.title })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun updatingANoteEmitsANewList() = runTest {
        val id = db.noteDao().insert(Note(title = "Draft"))
        db.noteDao().observeAll().test {
            assertEquals(listOf("Draft"), awaitItem().map { it.title })
            db.noteDao().update(Note(id = id, title = "Final"))
            assertEquals(listOf("Final"), awaitItem().map { it.title })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun writingToAnotherTableDoesNotEmit() = runTest {
        db.noteDao().insert(Note(title = "Note"))
        db.noteDao().observeAll().test {
            awaitItem() // current rows
            db.tagDao().insert(Tag(name = "urgent")) // a write, but to `tags`
            realPause()
            expectNoEvents()
            report("Q27 Room flow after a write to tags", "no emission")

            db.noteDao().insert(Note(title = "Second")) // control: a write to `notes` does emit
            assertEquals(2, awaitItem().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * The same test against a hand-made "invalidate on every write" flow:
     * it cannot tell which table changed, so it re-queries (and emits) for the tag write too.
     */
    @Test
    fun customInvalidateFlowEmitsForUnrelatedWrites() = runTest {
        val invalidations = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
        suspend fun write(block: suspend () -> Unit) { block(); invalidations.emit(Unit) }
        val notes = invalidations.onStart { emit(Unit) }.map { db.noteDao().getAll() }

        write { db.noteDao().insert(Note(title = "Note")) }
        notes.test {
            awaitItem()
            write { db.tagDao().insert(Tag(name = "urgent")) }
            val again = awaitItem()
            report("Q27 custom invalidate flow after a write to tags", "emitted again: ${again.map { it.title }}")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
