package com.example.notes

import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.system.measureNanoTime

/**
 * Q21: 50,000 notes, the same query with and without Index("created_at").
 * The query is selective (the newest 0.5 % of rows), which is where an index matters.
 */
@RunWith(AndroidJUnit4::class)
class Q21IndexPlanTest {
    private lateinit var db: AppDatabase
    private val rows = 50_000
    private val threshold = (rows - rows / 200).toLong() // created_at > 49,750 -> 249 rows
    private val query = "SELECT * FROM notes WHERE created_at > ?"

    @Before fun setUp() {
        db = inMemoryDb()
        runBlocking {
            db.withTransaction {
                // seed script: 50k notes, created_at = 1..50,000, in batches of 1,000
                (1..rows).chunked(1_000).forEach { chunk ->
                    db.noteDao().insertAll(chunk.map { Note(title = "note $it", body = "body $it", createdAt = it.toLong()) })
                }
            }
        }
    }

    @After fun tearDown() = db.close()

    private fun plan(): String {
        val c = db.query("EXPLAIN QUERY PLAN $query", arrayOf<Any>(threshold))
        val lines = buildList { while (c.moveToNext()) add(c.getString(3)) }
        c.close()
        return lines.joinToString(" | ")
    }

    /** Median time of 15 runs, reading every row of the result. */
    private fun medianMicros(): Long {
        val times = List(15) {
            measureNanoTime {
                val c = db.query(query, arrayOf<Any>(threshold))
                while (c.moveToNext()) c.getLong(0)
                c.close()
            } / 1_000
        }.sorted()
        return times[times.size / 2]
    }

    @Test
    fun planAndTimeBeforeAndAfterIndex() {
        report("Q21 rows", db.query("SELECT COUNT(*) FROM notes", null).use { it.moveToFirst(); it.getInt(0) })
        val sql = db.openHelper.writableDatabase

        sql.execSQL("DROP INDEX index_notes_created_at")
        val planBefore = plan()
        val timeBefore = medianMicros()
        report("Q21 WITHOUT index plan", planBefore)
        report("Q21 WITHOUT index median", "$timeBefore µs")

        sql.execSQL("CREATE INDEX index_notes_created_at ON notes(created_at)")
        val planAfter = plan()
        val timeAfter = medianMicros()
        report("Q21 WITH index plan", planAfter)
        report("Q21 WITH index median", "$timeAfter µs")

        assertTrue(planBefore.startsWith("SCAN"))
        assertTrue(planAfter.contains("USING INDEX index_notes_created_at"))
    }
}
