package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.data.Address
import com.example.notes.data.AppDatabase
import com.example.notes.data.Contact
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Q10EmbeddedTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = inMemoryDb() }
    @After fun tearDown() = db.close()

    @Test
    fun embeddedWithPrefix() = runTest {
        val c = db.query("PRAGMA table_info(contacts)", null)
        val cols = buildList { while (c.moveToNext()) add("${c.getString(1)} ${c.getString(2)}") }
        c.close()
        report("Q10 contacts columns", cols)
        assertEquals(
            listOf("id", "name", "phones", "street", "city", "work_street", "work_city"),
            cols.map { it.substringBefore(' ') },
        )

        val dao = db.contactDao()
        dao.insert(Contact(name = "Aziz", homeAddress = Address("Amir Temur 1", "Tashkent"),
            workAddress = Address("Inha 9", "Tashkent"), phones = listOf("+998 90, office", "+998 71")))
        dao.insert(Contact(name = "Laylo", homeAddress = Address("Registon 5", "Samarkand"), workAddress = null))
        val all = dao.getAll()
        report("Q10 contacts", all)
        assertEquals("Inha 9", all[0].workAddress?.street)
        assertEquals(listOf("+998 90, office", "+998 71"), all[0].phones)
        assertNull(all[1].workAddress) // all work_ columns NULL -> embedded object is null
    }
}
