package com.example.notes

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Q26: DAO tests against a real SQLite, in memory (slide 25).
 * @Before builds a NEW database for every test, @After closes it: no test sees another's rows.
 */
@RunWith(AndroidJUnit4::class)
class NoteDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: NoteDao

    @Before
    fun createDb() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = db.noteDao()
    }

    @After
    fun closeDb() = db.close()

    @Test
    fun insertAndRead() = runTest {
        val id = dao.insert(Note(title = "A", body = "first"))
        val read = dao.getById(id)!!
        assertEquals("A", read.title)
        assertEquals("first", read.body)
        assertEquals(listOf("A"), dao.observeAll().first().map { it.title })
    }

    @Test
    fun update() = runTest {
        val id = dao.insert(Note(title = "Draft"))
        val changed = dao.update(dao.getById(id)!!.copy(title = "Final", pinned = true))
        assertEquals(1, changed)
        val read = dao.getById(id)!!
        assertEquals("Final", read.title)
        assertEquals(true, read.pinned)
    }

    @Test
    fun delete() = runTest {
        val keep = dao.insert(Note(title = "keep"))
        val gone = dao.insert(Note(title = "gone"))
        assertEquals(1, dao.delete(dao.getById(gone)!!))
        assertNull(dao.getById(gone))
        assertEquals(listOf(keep), dao.getAll().map { it.id })
    }

    @Test
    fun orderingNewestFirst() = runTest {
        dao.insertAll(listOf(
            Note(title = "middle", createdAt = 2_000),
            Note(title = "oldest", createdAt = 1_000),
            Note(title = "newest", createdAt = 3_000),
        ))
        assertEquals(listOf("newest", "middle", "oldest"), dao.observeNewestFirst().first().map { it.title })
    }

    @Test
    fun searchWithParameter() = runTest {
        dao.insertAll(listOf(Note(title = "Room lecture"), Note(title = "Retrofit lecture"), Note(title = "Shopping")))
        assertEquals(setOf("Room lecture", "Retrofit lecture"), dao.search("lecture").first().map { it.title }.toSet())
        assertEquals(listOf("Room lecture"), dao.search("room").first().map { it.title }) // ASCII case-insensitive
        assertEquals(emptyList<Note>(), dao.search("nothing").first())
    }

    @Test
    fun upsertInsertsThenUpdates() = runTest {
        val id = dao.upsert(Note(title = "new"))
        assertEquals(1, dao.count())
        val second = dao.upsert(Note(id = id, title = "updated"))
        assertEquals(-1L, second) // -1 = updated an existing row, nothing inserted
        assertEquals(1, dao.count())
        assertEquals("updated", dao.getById(id)!!.title)
    }

    @Test
    fun everyTestStartsWithAnEmptyDatabase() = runTest {
        assertEquals(0, dao.count())
    }
}
