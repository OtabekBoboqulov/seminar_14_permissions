package com.example.notes.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class ConvertersTest {
    private val c = Converters()

    private fun roundTrip(tags: List<String>): List<String> {
        val column = c.tagsToJson(tags)
        println("stored column: $column")
        return c.jsonToTags(column)
    }

    @Test fun emptyTagList() = assertEquals(emptyList<String>(), roundTrip(emptyList()))

    @Test fun tagWithComma() =
        assertEquals(listOf("work, urgent", "home"), roundTrip(listOf("work, urgent", "home")))

    @Test fun tagWithQuote() =
        assertEquals(listOf("say \"hi\"", "it's"), roundTrip(listOf("say \"hi\"", "it's")))

    @Test fun nullInstant() {
        assertNull(c.instantToLong(null))
        assertNull(c.longToInstant(null))
    }

    @Test fun instant() {
        val now = Instant.ofEpochMilli(1_796_116_845_593)
        assertEquals(now, c.longToInstant(c.instantToLong(now)))
    }

    @Test fun priorityByName() {
        Priority.entries.forEach { assertEquals(it, c.stringToPriority(c.priorityToString(it))) }
        assertEquals("HIGH", c.priorityToString(Priority.HIGH))
    }

    /** Why the lecture's comma-joining is not enough. */
    @Test fun commaJoiningBreaksOnComma() {
        val tags = listOf("work, urgent")
        val joined = tags.joinToString(",")
        val back = joined.split(",")
        println("comma-joined '$joined' read back as $back")
        assertEquals(listOf("work", " urgent"), back)
    }
}
