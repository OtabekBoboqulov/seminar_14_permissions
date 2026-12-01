package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.AppDatabase
import com.example.notes.data.Note
import com.example.notes.data.NoteTagCrossRef
import com.example.notes.data.Tag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Q20ManyToManyTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = inMemoryDb() }
    @After fun tearDown() = db.close()

    @Test
    fun bothDirections() = runTest {
        val tags = db.tagDao()
        val exam = db.noteDao().insert(Note(title = "Exam plan"))
        val shop = db.noteDao().insert(Note(title = "Shopping"))
        val work = tags.insert(Tag(name = "work"))
        val urgent = tags.insert(Tag(name = "urgent"))
        val home = tags.insert(Tag(name = "home"))
        listOf(exam to work, exam to urgent, shop to urgent, shop to home, shop to home /* twice: ignored */)
            .forEach { (n, t) -> tags.addTag(NoteTagCrossRef(n, t)) }

        tags.observeNotesWithTags().first().forEach {
            report("Q20 note -> tags", "${it.note.title} -> ${it.tags.map(Tag::name)}")
        }
        tags.observeTagsWithNotes().first().forEach {
            report("Q20 tag -> notes", "${it.tag.name} -> ${it.notes.map(Note::title)}")
        }
        assertEquals(listOf("work", "urgent"), tags.noteWithTags(exam)!!.tags.map { it.name })
        assertEquals(setOf("Exam plan", "Shopping"), tags.tagWithNotes(urgent)!!.notes.map { it.title }.toSet())

        // deleting a note removes only its junction rows (CASCADE), the tags stay
        db.noteDao().deleteById(shop)
        report("Q20 after deleting 'Shopping'", tags.observeTagsWithNotes().first().map { "${it.tag.name}=${it.notes.size}" })
        assertEquals(0, tags.tagWithNotes(home)!!.notes.size)

        val c = db.query("PRAGMA index_list(note_tag)", null)
        while (c.moveToNext()) report("Q20 note_tag index", c.getString(1))
        c.close()
    }
}
