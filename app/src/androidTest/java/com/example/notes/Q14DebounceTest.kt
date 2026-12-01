package com.example.notes

import com.example.notes.data.NoteRepository
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import com.example.notes.ui.notes.NoteViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections

/**
 * Q14: "types" a word into the search box one character every 80 ms (fast typing)
 * and counts the SELECT ... LIKE statements Room really executes (setQueryCallback).
 */
@RunWith(AndroidJUnit4::class)
class Q14DebounceTest {

    private fun typeAndCount(debounceMs: Long, word: String): List<String> = runBlocking {
        val log = Collections.synchronizedList(mutableListOf<String>())
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .setQueryCallback({ sql, args -> if ("LIKE" in sql) log += "$sql  args=$args" }, Runnable::run)
            .build()
        db.noteDao().insertAll(listOf(Note(title = "Salom dunyo"), Note(title = "Salomat bo'ling"), Note(title = "Xayr")))

        val vm = NoteViewModel(NoteRepository(db.noteDao()), searchDebounceMs = debounceMs)
        val ui = CoroutineScope(Dispatchers.Main)
        ui.launch { vm.notes.collect { } } // the screen is subscribed
        for (i in 1..word.length) {
            vm.onQueryChange(word.take(i))
            delay(80)
        }
        delay(1_000) // let the last debounce fire and the query finish
        val results = vm.notes.value.map { it.title }
        report("Q14 debounce=$debounceMs results", results)
        ui.cancel(); db.close()
        log
    }

    @Test
    fun countQueries() {
        val word = "salomat"
        val without = typeAndCount(0, word)
        val with = typeAndCount(300, word)
        report("Q14 typed '$word' (${word.length} keystrokes, 80 ms apart)", "")
        report("Q14 WITHOUT debounce: ${without.size} LIKE queries", "")
        without.forEach { report("Q14   no-debounce SQL", it) }
        report("Q14 WITH debounce(300): ${with.size} LIKE queries", "")
        with.forEach { report("Q14   debounce SQL", it) }
        assertEquals(1, with.size)
        assertTrue(without.size >= word.length)
    }
}
