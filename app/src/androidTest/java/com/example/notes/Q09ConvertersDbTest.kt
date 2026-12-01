package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class Q09ConvertersDbTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = inMemoryDb() }
    @After fun tearDown() = db.close()

    @Test
    fun instantColumnRoundTripsIncludingNull() = runTest {
        val dao = db.noteDao()
        val t = Instant.ofEpochMilli(1_796_116_845_593)
        val a = dao.insert(Note(title = "edited", updatedAt = t))
        val b = dao.insert(Note(title = "never edited", updatedAt = null))
        assertEquals(t, dao.getById(a)?.updatedAt)
        assertNull(dao.getById(b)?.updatedAt)
        val c = db.query("SELECT typeof(updated_at), updated_at FROM notes ORDER BY id", null)
        while (c.moveToNext()) report("Q09 updated_at column", "${c.getString(0)} ${c.getString(1)}")
        c.close()
    }
}
