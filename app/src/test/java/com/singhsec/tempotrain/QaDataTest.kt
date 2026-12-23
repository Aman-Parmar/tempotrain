package com.singhsec.tempotrain

import android.content.Context
import androidx.room.Room
import com.singhsec.tempotrain.data.Catalog
import com.singhsec.tempotrain.data.Exercise
import com.singhsec.tempotrain.data.Exporter
import com.singhsec.tempotrain.data.IntervalPreset
import com.singhsec.tempotrain.data.Routine
import com.singhsec.tempotrain.data.RoutineExercise
import com.singhsec.tempotrain.data.Session
import com.singhsec.tempotrain.data.SetLog
import com.singhsec.tempotrain.data.Settings
import com.singhsec.tempotrain.data.SettingsStore
import com.singhsec.tempotrain.data.TempoDatabase
import com.singhsec.tempotrain.reminder.Reminders
import com.singhsec.tempotrain.sync.PhoneSync
import com.singhsec.tempotrain.ui.ActiveSession
import com.singhsec.tempotrain.ui.ActiveSessionStore
import com.singhsec.tempotrain.ui.PlannedSet
import com.singhsec.tempotrain.widget.WidgetText
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Calendar

/** Exhaustive QA: Room, settings, persistence, sync ingest, reminders, widget. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QaDataTest {
    private lateinit var context: Context
    private lateinit var db: TempoDatabase

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, TempoDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun tearDown() { db.close() }

    @Test fun roomCrudAndCascades() = runBlocking<Unit> {
        val dao = db.dao()
        val exId = dao.insertExercise(Exercise(name = "Bench", muscle = "Chest", equipment = "Barbell"))
        val customId = dao.insertExercise(
            Exercise(name = "Mine", muscle = "Core", equipment = "Other", custom = true))
        assertEquals(1, dao.customExerciseCount())
        dao.deleteCustomExercise(exId) // built-in protected
        assertEquals(2, dao.exercisesOnce().size)
        dao.deleteCustomExercise(customId)
        assertEquals(1, dao.exercisesOnce().size)

        val routineId = dao.insertRoutine(Routine(name = "Push", sort = 0))
        val itemId = dao.insertRoutineExercise(
            RoutineExercise(routineId = routineId, exerciseId = exId, exerciseName = "Bench"))
        dao.updateRoutineExercise(
            dao.routineExercisesOnce(routineId)[0].copy(sets = 5, supersetGroup = "A"))
        assertEquals(5, dao.routineExercisesOnce(routineId)[0].sets)
        assertEquals("A", dao.routineExercisesOnce(routineId)[0].supersetGroup)
        dao.deleteRoutineExercise(itemId)
        assertTrue(dao.routineExercisesOnce(routineId).isEmpty())

        // Session + sets; deleting routine keeps history; deleting session cascades sets.
        val sessionId = dao.insertSession(
            Session(routineId = routineId, name = "Push", startedAt = 1000, endedAt = 2000))
        dao.insertSetLogs(listOf(
            SetLog(sessionId = sessionId, exerciseName = "Bench", setIndex = 1,
                weightKg = 85.0, reps = 8, completedAt = 1500)))
        dao.deleteRoutine(routineId)
        assertEquals(0, dao.routineCount())
        assertEquals(1, dao.sessionsOnce().size)
        assertEquals(1, dao.setLogsOnce().size)
        dao.deleteSession(sessionId)
        assertTrue(dao.sessionsOnce().isEmpty())
        assertTrue(dao.setLogsOnce().isEmpty())
        // Flows emit current state.
        assertEquals(1, dao.exercises().first().size)
    }

    @Test fun roomPresetsAndExternalIdDedupe() = runBlocking<Unit> {
        val dao = db.dao()
        dao.insertPresets(Catalog.presets)
        val customId = dao.insertPreset(IntervalPreset(
            name = "Mine", mode = "CUSTOM", workSec = 30, restSec = 15, rounds = 6, custom = true))
        val builtInId = dao.presetsOnce().first { !it.custom }.id
        dao.deletePreset(builtInId) // built-in protected
        assertTrue(dao.presetsOnce().any { it.id == builtInId })
        dao.deletePreset(customId)
        assertFalse(dao.presetsOnce().any { it.id == customId })

        val first = dao.insertSession(Session(
            name = "Watch", startedAt = 1000, endedAt = 2000, source = "watch", externalId = "u1"))
        val dupe = dao.insertSession(Session(
            name = "Watch", startedAt = 1000, endedAt = 2000, source = "watch", externalId = "u1"))
        assertTrue(first > 0)
        assertEquals(-1L, dupe) // IGNORE on unique externalId
        assertEquals(1, dao.sessionCountByExternalId("u1"))
        // Phone sessions (null externalId) never collide.
        assertTrue(dao.insertSession(Session(name = "A", startedAt = 1, endedAt = 2)) > 0)
        assertTrue(dao.insertSession(Session(name = "A", startedAt = 1, endedAt = 2)) > 0)
    }

    @Test fun importAllIdempotentAndWithinFileDuplicates() = runBlocking<Unit> {
        val dao = db.dao()
        val json = Exporter.json(
            exercises = listOf(
                Exercise(1, "Squat", "Legs", "Barbell", custom = true),
                Exercise(2, "squat", "Legs", "Barbell", custom = true) // within-file dupe
            ),
            routines = listOf(Routine(1, "Leg Day", "Day 3", "PPL")),
            routineExercises = listOf(
                RoutineExercise(1, 1, 1, "Squat", 4, 5, 8, 100.0, 8.0, 180, "", 0)),
            sessions = listOf(Session(1, 1, "Leg Day", 1_700_000_000_000, 1_700_003_600_000)),
            sets = listOf(SetLog(1, 1, 1, "Squat", 1, 100.0, 5, 8.0, false, "", 1_700_000_100_000)),
            presets = listOf(
                IntervalPreset(name = "Mine", mode = "CUSTOM", workSec = 30, restSec = 15,
                    rounds = 6, custom = true),
                IntervalPreset(name = "mine", mode = "CUSTOM", workSec = 30, restSec = 15,
                    rounds = 6, custom = true)
            )
        )
        val imported = Exporter.parseJson(json)
        val (sessions1, routines1, skipped1) = dao.importAll(
            imported.exercises, imported.routines, imported.sessions, imported.presets)
        assertEquals(1, sessions1); assertEquals(1, routines1); assertEquals(0, skipped1)
        assertEquals(1, dao.exercisesOnce().size)
        assertEquals(1, dao.presetsOnce().size)
        assertEquals(1, dao.routineExercisesOnce(dao.routinesOnce()[0].id).size)
        // Re-import same backup: everything skipped/deduped, counts unchanged.
        val again = Exporter.parseJson(json)
        val (sessions2, routines2, skipped2) = dao.importAll(
            again.exercises, again.routines, again.sessions, again.presets)
        assertEquals(0, sessions2); assertEquals(0, routines2); assertEquals(1, skipped2)
        assertEquals(1, dao.sessionsOnce().size)
        assertEquals(1, dao.setLogsOnce().size)
        assertEquals(1, dao.routinesOnce().size)
    }

    @Test fun deleteAllHistoryKeepsRoutines() = runBlocking<Unit> {
        val dao = db.dao()
        val routineId = dao.insertRoutine(Routine(name = "Push"))
        val sessionId = dao.insertSession(Session(name = "Push", startedAt = 1, endedAt = 2))
        dao.insertSetLog(SetLog(sessionId = sessionId, exerciseName = "Bench", setIndex = 1,
            weightKg = 85.0, reps = 8, completedAt = 2))
        dao.deleteAllSetLogs(); dao.deleteAllSessions()
        assertTrue(dao.sessionsOnce().isEmpty())
        assertTrue(dao.setLogsOnce().isEmpty())
        assertEquals(1, dao.routineCount())
        assertEquals(routineId, dao.routinesOnce()[0].id)
    }

    @Test fun watchIngestDedupeAndRejects() = runBlocking<Unit> {
        val dao = db.dao()
        val now = System.currentTimeMillis()
        val payload = "{\"id\":\"w-1\",\"name\":\"Push\",\"startedAt\":${now - 3600000}," +
            "\"endedAt\":$now,\"sets\":[{\"exercise\":\"Bench\",\"set\":1,\"weightKg\":85," +
            "\"reps\":8,\"completedAt\":$now}]}"
        assertTrue(PhoneSync.ingestWatchSession(dao, payload, now))
        assertFalse(PhoneSync.ingestWatchSession(dao, payload, now)) // redelivery deduped
        assertEquals(1, dao.sessionsOnce().size)
        assertEquals(1, dao.setLogsOnce().size)
        assertFalse(PhoneSync.ingestWatchSession(dao, "{\"sets\":[]}", now))
        assertFalse(PhoneSync.ingestWatchSession(dao, "garbage", now))
        assertEquals(1, dao.sessionsOnce().size)
    }

    @Test fun settingsStoreRoundTripAndConcurrency() = runBlocking<Unit> {
        val store = SettingsStore(context)
        val updated = store.update {
            Settings(onboarded = true, goal = "Conditioning", equipment = "Dumbbells",
                experience = "Beginner", unit = "lb", defaultRestSec = 120,
                soundCues = false, hapticCues = false, theme = "light",
                reminders = true, reminderHour = 7, nextWorkoutName = "Leg Day",
                streak = 5, proCached = true)
        }
        assertEquals("lb", updated.unit)
        val read = store.settings.first()
        assertEquals(updated, read)
        // Concurrent atomic updates cannot clobber each other.
        store.update { it.copy(streak = 0) }
        (1..20).map { async { store.update { s -> s.copy(streak = s.streak + 1) } } }.awaitAll()
        assertEquals(20, store.settings.first().streak)
        store.update { Settings() } // reset for other tests
    }

    @Test fun activeSessionStorePersistence() {
        val session = ActiveSession("Push", 3L, System.currentTimeMillis(),
            listOf(PlannedSet("Bench", 1, 85.0, 8, done = true, completedAt = 123L)))
        ActiveSessionStore.save(context, session)
        val loaded = ActiveSessionStore.load(context)!!
        assertEquals("Push", loaded.name)
        assertTrue(loaded.sets[0].done)
        ActiveSessionStore.save(context, null)
        assertNull(ActiveSessionStore.load(context))
        // Corrupt + future-dated payloads are dropped, never crash.
        context.getSharedPreferences("tempotrain_active_session", Context.MODE_PRIVATE)
            .edit().putString("json", "{broken").commit()
        assertNull(ActiveSessionStore.load(context))
        val future = session.copy(startedAt = System.currentTimeMillis() + 3600_000)
        assertNull(ActiveSessionStore.parse(ActiveSessionStore.serialize(future)))
    }

    @Test fun reminderDelayLogic() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 16, 30, 0); set(Calendar.MILLISECOND, 0)
        }
        assertEquals(30L, Reminders.delayMinutes(17, now))
        assertEquals(23L * 60 + 30, Reminders.delayMinutes(16, now)) // tomorrow
        assertEquals(24L * 60, Reminders.delayMinutes(16, Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 16, 0, 0); set(Calendar.MILLISECOND, 0)
        }))
        // Hour clamped.
        assertTrue(Reminders.delayMinutes(99, now) in 1..(24 * 60))
        assertTrue(Reminders.delayMinutes(-3, now) in 1..(24 * 60))
    }

    @Test fun widgetText() {
        assertEquals("Push Day", WidgetText.nextLabel(null))
        assertEquals("Push Day", WidgetText.nextLabel("   "))
        assertEquals("Leg Day", WidgetText.nextLabel(" Leg Day "))
        assertEquals("TAP TO START TRAINING", WidgetText.streakLabel(0))
        assertEquals("3-DAY STREAK — KEEP IT ALIVE", WidgetText.streakLabel(3))
        assertEquals("TAP TO START TRAINING", WidgetText.streakLabel(-1))
    }
}
