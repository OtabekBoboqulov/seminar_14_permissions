package com.example.notes

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.notes.data.AppDatabase
import com.example.notes.data.MIGRATION_1_2
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Migrations are tested against the exported schemas in app/schemas (Q22-Q25). */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val testDb = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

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

        val c = db.query("SELECT id, title, priority FROM notes ORDER BY id")
        val rows = buildList { while (c.moveToNext()) add("${c.getLong(0)} ${c.getString(1)} ${c.getString(2)}") }
        c.close()
        report("Q24 rows after 1->2", rows)
        assertEquals(listOf("1 Buy milk NORMAL", "2 Read lecture NORMAL"), rows)
    }
}
