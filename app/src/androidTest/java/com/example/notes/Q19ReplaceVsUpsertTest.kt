package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import com.example.notes.data.Notebook
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Q19ReplaceVsUpsertTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = inMemoryDb() }
    @After fun tearDown() = db.close()

    private suspend fun seed(): Long {
        val id = db.notebookDao().insert(Notebook(id = 1, name = "Work"))
        db.noteDao().insertAll(List(3) { Note(title = "note $it", notebookId = id) })
        return id
    }

    @Test
    fun replaceDeletesTheParentAndCascadesToChildren() = runTest {
        seed()
        report("Q19 REPLACE: notes before", db.noteDao().count())
        val returned = db.notebookDao().insertOrReplace(Notebook(id = 1, name = "Work (renamed)"))
        val after = db.noteDao().count()
        report("Q19 REPLACE: returned row id $returned, notes after", after)
        assertEquals(0, after)
    }

    @Test
    fun upsertUpdatesInPlaceAndKeepsChildren() = runTest {
        seed()
        report("Q19 UPSERT: notes before", db.noteDao().count())
        val returned = db.notebookDao().upsert(Notebook(id = 1, name = "Work (renamed)"))
        val after = db.noteDao().count()
        report("Q19 UPSERT: returned $returned, notes after", after)
        assertEquals(3, after)
        val c = db.query("SELECT name FROM notebooks WHERE id = 1", null)
        c.moveToFirst(); assertEquals("Work (renamed)", c.getString(0)); c.close()
    }
}
