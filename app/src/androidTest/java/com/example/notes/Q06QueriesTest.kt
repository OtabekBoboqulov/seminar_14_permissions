package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Q06QueriesTest {
    private lateinit var db: AppDatabase

    @Before fun setUp() { db = inMemoryDb() }
    @After fun tearDown() = db.close()

    @Test
    fun queries() = runTest {
        val dao = db.noteDao()
        dao.insertAll(
            listOf(
                Note(title = "Salom dunyo", createdAt = 1_000),
                Note(title = "Привет мир", createdAt = 2_000),
                Note(title = "привет ещё раз", createdAt = 3_000),
                Note(title = "Xayr", createdAt = 4_000),
            )
        )
        val newest = dao.observeNewestFirst().first().map { it.title }
        report("Q06 newest first", newest)
        assertEquals("Xayr", newest.first())

        assertEquals("Привет мир", dao.getById(2)?.title)
        assertNull(dao.getById(99))
        assertEquals(4, dao.count())
        report("Q06 createdAfter(2000)", dao.createdAfter(2_000).map { it.title })
        assertEquals(2, dao.createdAfter(2_000).size)

        for (q in listOf("Salom", "salom", "SALOM", "Привет", "привет", "ПРИВЕТ")) {
            report("Q06 search('$q')", dao.search(q).first().map { it.title })
        }
        // Latin is case-insensitive everywhere. On Android's framework SQLite (built with ICU)
        // Cyrillic is case-insensitive too; plain SQLite (host, BundledSQLiteDriver) is ASCII-only.
        assertEquals(1, dao.search("salom").first().size)
        assertEquals(2, dao.search("Привет").first().size)
        assertEquals(2, dao.search("привет").first().size)
        assertEquals(2, dao.search("ПРИВЕТ").first().size)
    }
}
