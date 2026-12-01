package com.example.notes

import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.notes.data.DatabaseProvider
import com.example.notes.data.Note
import com.example.notes.data.NoteTagCrossRef
import com.example.notes.data.Notebook
import com.example.notes.data.Priority
import com.example.notes.data.Tag
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Not a test of behaviour: fills the app's real database with demo data for screenshots.
 * Run: adb shell am instrument -w -e class com.example.notes.SeedDemoData com.example.notes.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class SeedDemoData {
    @Test
    fun seed() = runTest {
        val db = DatabaseProvider.getDatabase(InstrumentationRegistry.getInstrumentation().targetContext)
        db.withTransaction {
            db.openHelper.writableDatabase.execSQL("DELETE FROM note_tag")
            db.openHelper.writableDatabase.execSQL("DELETE FROM notes")
            db.openHelper.writableDatabase.execSQL("DELETE FROM tags")
            db.openHelper.writableDatabase.execSQL("DELETE FROM notebooks")
            val day = 86_400_000L
            val now = System.currentTimeMillis()
            val uni = db.notebookDao().insert(Notebook(name = "University"))
            val home = db.notebookDao().insert(Notebook(name = "Home"))
            val notes = db.noteDao()
            val room = notes.insert(Note(title = "Room seminar 15", body = "Entities, DAOs, migrations, tests", createdAt = now - 1 * day, pinned = true, notebookId = uni, priority = Priority.HIGH))
            val exam = notes.insert(Note(title = "Mobile dev exam", body = "Lectures 17-21, practice questions", createdAt = now - 3 * day, notebookId = uni))
            val retro = notes.insert(Note(title = "Retrofit recap", body = "Lecture 20: GitHub users", createdAt = now - 5 * day, notebookId = uni))
            val shop = notes.insert(Note(title = "Bozor", body = "non, sut, tuxum", createdAt = now - 2 * day, notebookId = home))
            notes.insert(Note(title = "Привет, план на неделю", body = "Cyrillic search check", createdAt = now - 4 * day, pinned = true))
            notes.insert(Note(title = "Salom dunyo", body = "", createdAt = now - 6 * day))
            val tags = db.tagDao()
            val study = tags.insert(Tag(name = "study"))
            val urgent = tags.insert(Tag(name = "urgent"))
            val family = tags.insert(Tag(name = "family"))
            listOf(room to study, room to urgent, exam to study, exam to urgent, retro to study, shop to family)
                .forEach { (n, t) -> tags.addTag(NoteTagCrossRef(n, t)) }
        }
    }
}
