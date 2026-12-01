package com.example.notes.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

data class Address(
    val street: String,
    val city: String,
)

@Entity(tableName = "contacts")
data class Contact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @Embedded val homeAddress: Address,
    @Embedded(prefix = "work_") val workAddress: Address?,
    // Q9 converter in use: List<String> stored as a JSON array
    val phones: List<String> = emptyList(),
)

@Dao
interface ContactDao {
    @Insert
    suspend fun insert(contact: Contact): Long

    @Query("SELECT * FROM contacts")
    suspend fun getAll(): List<Contact>
}
