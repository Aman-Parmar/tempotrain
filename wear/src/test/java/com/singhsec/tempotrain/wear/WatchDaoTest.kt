package com.singhsec.tempotrain.wear

import androidx.room.Room
import com.singhsec.tempotrain.wear.data.WatchDatabase
import com.singhsec.tempotrain.wear.data.WatchWorkout
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WatchDaoTest {
    private lateinit var db: WatchDatabase

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(), WatchDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After fun tearDown() {
        db.close()
    }

    private fun workout(
        name: String = "Push Day", startedAt: Long = 1_000L,
        payload: String = """{"id":"a","sets":[]}""", synced: Boolean = false
    ) = WatchWorkout(
        name = name, startedAt = startedAt, endedAt = startedAt + 500L,
        payloadJson = payload, synced = synced
    )

    @Test fun insertReturnsIdAndCounts() = runBlocking<Unit> {
        val dao = db.dao()
        assertEquals(0, dao.count())
        val id = dao.insert(workout())
        assertTrue(id > 0)
        assertEquals(1, dao.count())
        val stored = dao.unsynced().single()
        assertEquals(id, stored.id)
        assertEquals("Push Day", stored.name)
        assertEquals(1_000L, stored.startedAt)
        assertEquals(1_500L, stored.endedAt)
        assertEquals("""{"id":"a","sets":[]}""", stored.payloadJson)
        assertEquals(false, stored.synced)
    }

    @Test fun unsyncedExcludesSyncedAndOrdersByStartedAt() = runBlocking<Unit> {
        val dao = db.dao()
        dao.insert(workout(name = "Later", startedAt = 3_000L))
        dao.insert(workout(name = "Synced", startedAt = 1_000L, synced = true))
        dao.insert(workout(name = "Earlier", startedAt = 2_000L))
        assertEquals(3, dao.count())
        assertEquals(listOf("Earlier", "Later"), dao.unsynced().map { it.name })
    }

    @Test fun updateMarksSyncedAndPersistsPayload() = runBlocking<Unit> {
        val dao = db.dao()
        val id = dao.insert(workout())
        val stored = dao.unsynced().single()
        dao.update(stored.copy(synced = true, payloadJson = """{"id":"b","sets":[1]}"""))
        assertTrue(dao.unsynced().isEmpty())
        assertEquals(1, dao.count())
        // Flipping back to unsynced (retry path) round-trips the new payload.
        dao.update(stored.copy(id = id, synced = false, payloadJson = """{"id":"b","sets":[1]}"""))
        assertEquals("""{"id":"b","sets":[1]}""", dao.unsynced().single().payloadJson)
    }

    @Test fun updateOfMissingRowIsNoOp() = runBlocking<Unit> {
        val dao = db.dao()
        dao.update(workout().copy(id = 999L, synced = true))
        assertEquals(0, dao.count())
        assertTrue(dao.unsynced().isEmpty())
    }

    @Test fun duplicatePayloadsGetDistinctRows() = runBlocking<Unit> {
        val dao = db.dao()
        val first = dao.insert(workout())
        val second = dao.insert(workout())
        assertTrue(first != second)
        assertEquals(2, dao.count())
        assertEquals(2, dao.unsynced().size)
    }

    @Test fun unicodeAndLongPayloadRoundTrips() = runBlocking<Unit> {
        val dao = db.dao()
        val payload = buildPayload(
            "Push 🏋 \"Day\"", 1_000L,
            listOf(LoggedSet("Bench — café", 1, 60.0, 8, completedAt = 2_000L)),
            id = "unicode-1", endedAt = 3_000L
        )
        dao.insert(workout(name = "Push 🏋", payload = payload))
        val stored = dao.unsynced().single()
        assertEquals(payload, stored.payloadJson)
        assertEquals("Push 🏋", stored.name)
    }
}
