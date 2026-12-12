package dev.nothingscroll

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nothingscroll.core.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.DayOfWeek

@RunWith(AndroidJUnit4::class)
class StorageTest {
    @Test fun roomCountsByDayAndPackage() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ScrollDatabase::class.java).build()
        try {
            val a = db.attempts()
            a.record("a", 10)
            a.record("a", 10)
            a.record("b", 10)
            a.record("a", 11)
            val entries = a.observe().first()
            assertEquals(3, entries.size)
            assertTrue(Daily(10,"a",2) in entries)
            a.clear()
            assertTrue(a.observe().first().isEmpty())
        } finally { db.close() }
    }

    @Test fun preferencesPersistAndRecover() = runBlocking {
        val store = SettingsStore(ApplicationProvider.getApplicationContext())
        val before = store.policy.first()
        val expected = Policy(enabled = false, strict = true, pauseMinutes = 7, scheduled = true,
            apps = mapOf(YouTube.pkg to Profile(true, Mode.SHIELD, true)),
            rules = listOf(Rule("demo.test","demo.test:id/button","Watch*","",true,true,Mode.EXIT,95)),
            periods = listOf(Period("Sleep", setOf(DayOfWeek.FRIDAY), 1320, 420)))
        try {
            store.update { expected }
            assertEquals(expected, SettingsStore(ApplicationProvider.getApplicationContext()).policy.first())
            assertFalse(decode("corrupt").enabled)
        } finally { store.update { before } }
    }
}
