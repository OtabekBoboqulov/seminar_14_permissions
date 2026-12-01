package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import com.example.notes.data.Notebook
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Q16RelationTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = inMemoryDb() }
    @After fun tearDown() = db.close()

    @Test
    fun notebookWithNotes() = runTest {
        val work = db.notebookDao().insert(Notebook(name = "Work"))
        val home = db.notebookDao().insert(Notebook(name = "Home"))
        db.noteDao().insertAll(listOf(
            Note(title = "Report", notebookId = work),
            Note(title = "Meeting", notebookId = work),
            Note(title = "Groceries", notebookId = home),
            Note(title = "Loose note"),
        ))
        val list = db.notebookDao().observeNotebooksWithNotes().first()
        list.forEach { report("Q16 notebook", "${it.notebook.name}: ${it.notes.map(Note::title)}") }
        assertEquals(listOf("Home", "Work"), list.map { it.notebook.name })
        assertEquals(2, list.first { it.notebook.name == "Work" }.notes.size)

        val c = db.query("PRAGMA foreign_key_list(notes)", null)
        while (c.moveToNext()) report("Q16 FK", "${c.getString(3)} -> ${c.getString(2)}.${c.getString(4)} on_delete=${c.getString(6)}")
        c.close()
        val i = db.query("PRAGMA index_list(notes)", null)
        while (i.moveToNext()) report("Q16 index", i.getString(1))
        i.close()
    }
}
