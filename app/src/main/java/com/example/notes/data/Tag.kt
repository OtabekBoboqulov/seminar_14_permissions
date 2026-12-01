package com.example.notes.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.Junction
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
data class Tag(
    @PrimaryKey(autoGenerate = true) val tagId: Long = 0,
    val name: String,
)

/** Q20: the junction table. One row = "this note has this tag". */
@Entity(
    tableName = "note_tag",
    primaryKeys = ["noteId", "tagId"],
    indices = [Index("tagId")], // noteId is already the first column of the primary key index
    foreignKeys = [
        ForeignKey(entity = Note::class, parentColumns = ["id"], childColumns = ["noteId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Tag::class, parentColumns = ["tagId"], childColumns = ["tagId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class NoteTagCrossRef(
    val noteId: Long,
    val tagId: Long,
)

data class NoteWithTags(
    @Embedded val note: Note,
    @Relation(
        parentColumn = "id",
        entityColumn = "tagId",
        associateBy = Junction(NoteTagCrossRef::class, parentColumn = "noteId", entityColumn = "tagId"),
    )
    val tags: List<Tag>,
)

data class TagWithNotes(
    @Embedded val tag: Tag,
    @Relation(
        parentColumn = "tagId",
        entityColumn = "id",
        associateBy = Junction(NoteTagCrossRef::class, parentColumn = "tagId", entityColumn = "noteId"),
    )
    val notes: List<Note>,
)

@Dao
interface TagDao {
    @Insert
    suspend fun insert(tag: Tag): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE) // tagging twice is not an error
    suspend fun addTag(ref: NoteTagCrossRef)

    @Query("DELETE FROM note_tag WHERE noteId = :noteId AND tagId = :tagId")
    suspend fun removeTag(noteId: Long, tagId: Long): Int

    @Transaction
    @Query("SELECT * FROM notes ORDER BY id")
    fun observeNotesWithTags(): Flow<List<NoteWithTags>>

    @Transaction
    @Query("SELECT * FROM tags ORDER BY name")
    fun observeTagsWithNotes(): Flow<List<TagWithNotes>>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :noteId")
    suspend fun noteWithTags(noteId: Long): NoteWithTags?

    @Transaction
    @Query("SELECT * FROM tags WHERE tagId = :tagId")
    suspend fun tagWithNotes(tagId: Long): TagWithNotes?
}
