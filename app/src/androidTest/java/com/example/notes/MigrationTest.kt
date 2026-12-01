package com.example.notes

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.notes.data.ALL_MIGRATIONS
import com.example.notes.data.AppDatabase
import com.example.notes.data.MIGRATION_1_2
import com.example.notes.data.MIGRATION_3_4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertFailsWith

/** Migrations are tested against the exported schemas in app/schemas (Q22-Q25). */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val testDb = "migration-test"
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun SupportSQLiteDatabase.rows(sql: String): List<String> {
        val c = query(sql)
        val out = buildList {
            while (c.moveToNext()) add((0 until c.columnCount).joinToString(" ") { c.getString(it) ?: "null" })
        }
        c.close()
        return out
    }

    /** Q24: version 1 with two rows -> MIGRATION_1_2 -> validated against 2.json. */
    @Test
    fun migrate1To2_keepsRowsAndFillsDefault() {
        helper.createDatabase(testDb, 1).apply {
            execSQL("INSERT INTO notes (id, title, body, created_at, pinned) VALUES (1, 'Buy milk', '', 1000, 0)")
            execSQL("INSERT INTO notes (id, title, body, created_at, pinned) VALUES (2, 'Read lecture', 'slides', 2000, 1)")
            close()
        }

        // runs the migration, then checks every table against schemas/.../2.json
        val db = helper.runMigrationsAndValidate(testDb, 2, true, MIGRATION_1_2)

        val rows = db.rows("SELECT id, title, priority FROM notes ORDER BY id")
        report("Q24 rows after 1->2", rows)
        assertEquals(listOf("1 Buy milk NORMAL", "2 Read lecture NORMAL"), rows)
    }

    /** v2 data incl. a notebook and tags, so we can see that the table rebuild keeps child rows. */
    private fun createV2WithData() {
        helper.createDatabase(testDb, 2).apply {
            execSQL("INSERT INTO notebooks (id, name) VALUES (1, 'Work')")
            execSQL("INSERT INTO notes (id, title, body, created_at, pinned, notebookId, updated_at, priority) VALUES (1, 'Report', 'draft text', 1000, 1, 1, 5000, 'HIGH')")
            execSQL("INSERT INTO notes (id, title, body, created_at, pinned, notebookId, updated_at, priority) VALUES (2, 'Groceries', 'milk, eggs', 2000, 0, NULL, NULL, 'NORMAL')")
            execSQL("INSERT INTO tags (tagId, name) VALUES (1, 'urgent')")
            execSQL("INSERT INTO note_tag (noteId, tagId) VALUES (1, 1)")
            execSQL("INSERT INTO note_tag (noteId, tagId) VALUES (2, 1)")
            close()
        }
    }

    /** Q25: @AutoMigration with @RenameColumn, validated against 3.json. */
    @Test
    fun autoMigrate2To3_renamesBodyToContent() {
        createV2WithData()
        val db = helper.runMigrationsAndValidate(testDb, 3, true)
        val notes = db.rows("SELECT id, title, content FROM notes ORDER BY id")
        report("Q25 2->3 notes", notes)
        assertEquals(listOf("1 Report draft text", "2 Groceries milk, eggs"), notes)
        val tags = db.rows("SELECT noteId, tagId FROM note_tag ORDER BY noteId")
        report("Q25 2->3 note_tag rows (must survive the rebuild)", tags)
        assertEquals(2, tags.size)
    }

    /** Q25: manual table rebuild that removes updated_at, validated against 4.json. */
    @Test
    fun migrate3To4_removesUpdatedAt_keepsEverythingElse() {
        createV2WithData()
        helper.runMigrationsAndValidate(testDb, 3, true).close()
        val db = helper.runMigrationsAndValidate(testDb, 4, true, MIGRATION_3_4)
        val columns = db.rows("PRAGMA table_info(notes)").map { it.split(" ")[1] }
        report("Q25 3->4 columns", columns)
        assertEquals(listOf("id", "title", "content", "created_at", "pinned", "notebookId", "priority"), columns)
        val notes = db.rows("SELECT id, title, content, pinned, notebookId, priority FROM notes ORDER BY id")
        report("Q25 3->4 notes", notes)
        assertEquals(listOf("1 Report draft text 1 1 HIGH", "2 Groceries milk, eggs 0 null NORMAL"), notes)
        assertEquals(2, db.rows("SELECT * FROM note_tag").size)
        assertEquals(emptyList<String>(), db.rows("PRAGMA foreign_key_check"))
    }

    /** Q29: v5 adds the users cache table, an @AutoMigration without spec. */
    @Test
    fun autoMigrate4To5_addsUsersTable() {
        createV2WithData()
        helper.runMigrationsAndValidate(testDb, 4, true, MIGRATION_3_4).close()
        val db = helper.runMigrationsAndValidate(testDb, 5, true)
        report("Q29 4->5 users columns", db.rows("PRAGMA table_info(users)").map { it.split(" ")[1] })
        assertEquals(2, db.rows("SELECT * FROM notes").size)
    }

    /** All the way from the oldest supported version, the way a long-absent user updates. */
    @Test
    fun migrateAll_1ToLatest() {
        helper.createDatabase(testDb, 1).apply {
            execSQL("INSERT INTO notes (id, title, body, created_at, pinned) VALUES (1, 'From v1', 'old body', 1000, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate(testDb, 5, true, *ALL_MIGRATIONS)
        val rows = db.rows("SELECT id, title, content, priority FROM notes")
        report("Q25 1->5 notes", rows)
        assertEquals(listOf("1 From v1 old body NORMAL"), rows)
    }

    /** A real Room database opened on a phone that still has v2 data. */
    private fun openRoom(name: String, configure: (androidx.room.RoomDatabase.Builder<AppDatabase>) -> Unit): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, name).also(configure).build()

    @Test
    fun shippingWithoutTheMigration_crashesOnOpen() {
        createV2WithData()
        val db = openRoom(testDb) { } // no addMigrations, no fallback
        val e = assertFailsWith<IllegalStateException> { runBlocking { db.noteDao().count() } }
        report("Q25 v2 data, app v4 WITHOUT migrations -> ${e::class.qualifiedName}", e.message)
        db.close()
    }

    @Test
    fun destructiveFallback_opensButLosesAllData() {
        createV2WithData()
        val db = openRoom(testDb) { it.fallbackToDestructiveMigration(dropAllTables = true) }
        val count = runBlocking { db.noteDao().count() }
        report("Q25 v2 data, app v4 with fallbackToDestructiveMigration -> notes", count)
        assertEquals(0, count)
        db.close()
    }

    @Test
    fun withAllMigrations_opensAndKeepsData() {
        createV2WithData()
        val db = openRoom(testDb) { it.addMigrations(*ALL_MIGRATIONS) }
        val titles = runBlocking { db.noteDao().getAll().map { it.title } }
        report("Q25 v2 data, app v4 with migrations -> notes", titles)
        assertEquals(listOf("Report", "Groceries"), titles)
        db.close()
    }
}
