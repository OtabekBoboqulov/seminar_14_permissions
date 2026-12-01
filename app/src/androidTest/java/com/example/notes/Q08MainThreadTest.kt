package com.example.notes

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertFailsWith

@RunWith(AndroidJUnit4::class)
class Q08MainThreadTest {
    /** Same database, with and without allowMainThreadQueries(), called on the main thread. */
    @Test
    fun allowMainThreadQueriesSwitchesTheCheckOff() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val strict = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val relaxed = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries().build()
        runBlocking { strict.noteDao().insert(Note(title = "x")); relaxed.noteDao().insert(Note(title = "x")) }

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val e = assertFailsWith<IllegalStateException> { strict.noteDao().getAllBlocking() }
            report("Q08 strict db on main", "${e::class.qualifiedName}: ${e.message}")
            val rows = relaxed.noteDao().getAllBlocking()
            report("Q08 allowMainThreadQueries db on main", "${rows.size} rows on ${Thread.currentThread().name}")
            assertEquals(1, rows.size)
        }
        strict.close(); relaxed.close()
        assertTrue(true)
    }
}
