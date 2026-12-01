package com.example.notes.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notes",
    indices = [Index("created_at"), Index("notebookId")],
    foreignKeys = [
        ForeignKey(
            entity = Notebook::class,
            parentColumns = ["id"],
            childColumns = ["notebookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    // Q25 (version 3): the column was renamed body -> content. The Kotlin name stays "body":
    // @ColumnInfo keeps Kotlin names and SQL names independent (slide 10).
    @ColumnInfo(name = "content")
    val body: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
    // Q16: null = not in a notebook. When set, SQLite enforces that the notebook exists.
    val notebookId: Long? = null,
    // Q23/Q24 (version 2): stored by name through Converters, existing rows get 'NORMAL'
    @ColumnInfo(defaultValue = "NORMAL")
    val priority: Priority = Priority.NORMAL,
) {
    // UI-only flag, not a column. It is declared in the body because Room needs a
    // constructor whose parameters all map to columns.
    @Ignore
    var isSelected: Boolean = false
}
