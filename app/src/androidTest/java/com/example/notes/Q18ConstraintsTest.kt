package com.example.notes

import android.database.sqlite.SQLiteConstraintException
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
import kotlin.test.assertFailsWith

/** Q18: constraints you did not test are constraints you do not have. */
@RunWith(AndroidJUnit4::class)
class Q18ConstraintsTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = inMemoryDb() }
    @After fun tearDown() = db.close()

    @Test
    fun foreignKeysAreEnforced() {
        val c = db.query("PRAGMA foreign_keys", null)
        c.moveToFirst()
        report("Q18 PRAGMA foreign_keys", c.getInt(0))
        assertEquals(1, c.getInt(0))
        c.close()
    }

    @Test
    fun deletingANotebookCascadesToItsNotes() = runTest {
        val id = db.notebookDao().insert(Notebook(name = "Work"))
        db.noteDao().insertAll(List(3) { Note(title = "n$it", notebookId = id) })
        db.noteDao().insert(Note(title = "loose"))
        assertEquals(4, db.noteDao().count())

        db.notebookDao().deleteById(id)
        report("Q18 cascade: notes left after deleting the notebook", db.noteDao().count())
        assertEquals(1, db.noteDao().count())
    }

    @Test
    fun noteWithUnknownNotebookIsRejected() = runTest {
        val e = assertFailsWith<SQLiteConstraintException> {
            db.noteDao().insert(Note(title = "orphan", notebookId = 42))
        }
        report("Q18 unknown notebookId -> ${e::class.qualifiedName}", e.message)
        assertEquals(0, db.noteDao().count())
    }

    /**
     * Note uses CASCADE, so RESTRICT is shown on two plain tables in the same database
     * (same connection, foreign_keys = ON).
     */
    @Test
    fun restrictBlocksDeletingAParentWithChildren() {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("CREATE TABLE r_notebook (id INTEGER PRIMARY KEY, name TEXT NOT NULL)")
        sql.execSQL(
            "CREATE TABLE r_note (id INTEGER PRIMARY KEY, title TEXT NOT NULL, " +
                "notebookId INTEGER REFERENCES r_notebook(id) ON DELETE RESTRICT)"
        )
        sql.execSQL("CREATE INDEX r_note_nb ON r_note(notebookId)")
        sql.execSQL("INSERT INTO r_notebook VALUES (1, 'Work')")
        sql.execSQL("INSERT INTO r_note VALUES (1, 'child', 1)")

        val e = assertFailsWith<SQLiteConstraintException> {
            sql.execSQL("DELETE FROM r_notebook WHERE id = 1")
        }
        report("Q18 RESTRICT delete -> ${e::class.qualifiedName}", e.message)

        // without children the delete works
        sql.execSQL("DELETE FROM r_note")
        sql.execSQL("DELETE FROM r_notebook WHERE id = 1")
    }
}
