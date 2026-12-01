package com.example.notes

import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.notes.data.AppDatabase

/** A fresh in-memory database: nothing is written to disk, every test starts clean. */
fun inMemoryDb(): AppDatabase =
    Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(),
        AppDatabase::class.java,
    ).allowMainThreadQueries().build()

/** Prints to logcat (tag = "SEMINAR") so the values can be copied into NOTES.md. */
fun report(tag: String, msg: Any?) {
    Log.i("SEMINAR", "$tag: $msg")
}
