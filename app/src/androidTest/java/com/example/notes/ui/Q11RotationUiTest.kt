package com.example.notes.ui

import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.MainActivity
import com.example.notes.report
import com.example.notes.ui.notes.NoteViewModel
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** UI test: rotates MainActivity twice and counts NoteViewModel instances. */
@RunWith(AndroidJUnit4::class)
class Q11RotationUiTest {

    private fun rotateTwice(byHand: Boolean): Int {
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_VM_BY_HAND, byHand)
        val before = NoteViewModel.instancesCreated.get()
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            Thread.sleep(1500)
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            Thread.sleep(1500)
        }
        return NoteViewModel.instancesCreated.get() - before
    }

    @Test
    fun byHandCreatesANewViewModelOnEveryRotation() {
        val created = rotateTwice(byHand = true)
        report("Q11 by hand: instances after start + 2 rotations", created)
        assertEquals(3, created)
    }

    @Test
    fun factoryKeepsOneViewModel() {
        val created = rotateTwice(byHand = false)
        report("Q11 factory: instances after start + 2 rotations", created)
        assertEquals(1, created)
    }
}
