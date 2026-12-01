package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.notes.data.DatabaseProvider
import com.example.notes.data.Note
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Q3: inserts three notes into the app's real database file (note_database) so it can be
 * opened in App Inspection -> Database Inspector (or pulled with adb run-as).
 */
@RunWith(AndroidJUnit4::class)
class Q03SeedOnDeviceTest {
    @Test
    fun insertThreeNotesIntoRealDatabase() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dao = DatabaseProvider.getDatabase(context).noteDao()
        listOf("Buy milk", "Read lecture 21", "Call mom").forEachIndexed { i, title ->
            dao.insert(Note(title = title, body = "body $i", pinned = i == 0))
        }
    }
}
