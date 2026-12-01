package com.example.notes

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertFailsWith

@RunWith(AndroidJUnit4::class)
class Q04DaoReturnValuesTest {
    private lateinit var db: AppDatabase

    @Before fun setUp() { db = inMemoryDb() }
    @After fun tearDown() = db.close()

    @Test
    fun returnValues() = runTest {
        val dao = db.noteDao()
        val id = dao.insert(Note(title = "A"))
        report("Q04 insert -> new row id", id)
        val ids = dao.insertAll(listOf(Note(title = "B"), Note(title = "C")))
        report("Q04 insertAll -> row ids", ids)
        val updated = dao.update(Note(id = id, title = "A2"))
        report("Q04 update(existing) -> rows changed", updated)
        val updatedMissing = dao.update(Note(id = 999, title = "ghost"))
        report("Q04 update(missing id 999) -> rows changed", updatedMissing)
        val deleted = dao.delete(Note(id = ids[0], title = "B"))
        report("Q04 delete(existing) -> rows deleted", deleted)
        val deletedMissing = dao.delete(Note(id = 999, title = "ghost"))
        report("Q04 delete(missing) -> rows deleted", deletedMissing)
        val byId = dao.deleteById(ids[1])
        report("Q04 deleteById(existing) -> rows deleted", byId)
        report("Q04 deleteById(missing) -> rows deleted", dao.deleteById(999))

        assertEquals(1L, id)
        assertEquals(listOf(2L, 3L), ids)
        assertEquals(1, updated)
        assertEquals(0, updatedMissing)
        assertEquals(1, deleted)
        assertEquals(0, deletedMissing)
        assertEquals(1, byId)
    }

    @Test
    fun duplicatePrimaryKeyWithDefaultStrategyThrows() = runTest {
        val dao = db.noteDao()
        dao.insert(Note(id = 5, title = "first"))
        val e = assertFailsWith<SQLiteConstraintException> {
            dao.insert(Note(id = 5, title = "duplicate"))
        }
        report("Q04 duplicate PK -> ${e::class.qualifiedName}", e.message)
    }
}
