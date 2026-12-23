package com.singhsec.tempotrain.wear

import com.singhsec.tempotrain.wear.data.WatchExercisePlan
import com.singhsec.tempotrain.wear.data.WatchRoutine
import com.singhsec.tempotrain.wear.data.WatchSync
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gap fixes: watch process-death restore, Tile deep-link, superset prompt. */
class GapFixTest {

    private val push = WatchRoutine("Push Day", "Day 1", listOf(
        WatchExercisePlan("Bench Press", 4, 5, 8, 60.0, 150, "A"),
        WatchExercisePlan("Dumbbell Curl", 3, 10, 15, 12.5, 60, "A"),
        WatchExercisePlan("Squat", 3, 5, 8, 80.0, 180)
    ))
    private val pull = WatchRoutine("Pull Day", "Day 2", listOf(
        WatchExercisePlan("Deadlift", 3, 3, 5, 100.0, 180)
    ))
    private val sync = WatchSync(listOf(push, pull), "Pull Day", 2, false, fromPhone = true)

    @Test fun activeWorkoutRoundTrips() {
        val now = 1_700_000_000_000L
        val workout = WatchActiveWorkout(
            routineName = "Push \"Day\"", startedAt = now - 60_000,
            exerciseIdx = 1, setIdx = 2, weightKg = 62.5, reps = 7,
            logged = listOf(
                LoggedSet("Bench Press", 1, 60.0, 8, completedAt = now - 50_000),
                LoggedSet("Bench Press", 2, 60.0, 7, completedAt = now - 10_000)
            )
        )
        val parsed = ActiveWorkoutStore.parse(ActiveWorkoutStore.serialize(workout), now)!!
        assertEquals(workout.routineName, parsed.routineName)
        assertEquals(workout.startedAt, parsed.startedAt)
        assertEquals(1, parsed.exerciseIdx)
        assertEquals(2, parsed.setIdx)
        assertEquals(62.5, parsed.weightKg, 1e-9)
        assertEquals(7, parsed.reps)
        assertEquals(workout.logged, parsed.logged)
    }

    @Test fun activeWorkoutRejectsStaleFutureAndCorrupt() {
        val now = 1_700_000_000_000L
        fun json(startedAt: Long) =
            """{"routine":"Push Day","startedAt":$startedAt,"exerciseIdx":0,""" +
                """"setIdx":1,"weightKg":60,"reps":8,"logged":[]}"""
        assertTrue(ActiveWorkoutStore.parse(json(now - 60_000), now) != null)
        assertNull(ActiveWorkoutStore.parse(json(now - 13L * 3600 * 1000), now))
        assertNull(ActiveWorkoutStore.parse(json(now + 60L * 60 * 1000), now))
        assertNull(ActiveWorkoutStore.parse("not json", now))
        assertNull(ActiveWorkoutStore.parse("""{"startedAt":$now}""", now))
        assertNull(ActiveWorkoutStore.parse(
            """{"routine":"  ","startedAt":$now}""", now))
    }

    @Test fun activeWorkoutClampsHostileValues() {
        val now = 1_700_000_000_000L
        val parsed = ActiveWorkoutStore.parse(
            """{"routine":"Push Day","startedAt":${now - 1000},"exerciseIdx":-5,""" +
                """"setIdx":999,"weightKg":99999,"reps":-3,"logged":[""" +
                """{"exercise":"","set":0,"weightKg":-1,"reps":5000,"completedAt":1}]}""",
            now)!!
        assertEquals(0, parsed.exerciseIdx)
        assertEquals(100, parsed.setIdx)
        assertEquals(2000.0, parsed.weightKg, 1e-9)
        assertEquals(0, parsed.reps)
        assertEquals("Exercise", parsed.logged[0].exercise)
        assertEquals(1, parsed.logged[0].set)
        assertEquals(0.0, parsed.logged[0].weightKg, 1e-9)
        assertEquals(1000, parsed.logged[0].reps)
    }

    @Test fun tileDeepLinkStartsNextWorkout() {
        // Tile tap: straight into the next workout, not home.
        assertEquals(Screen.Workout(pull), initialScreen(sync, null, startNextWorkout = true))
        // Normal launch: home.
        assertEquals(Screen.Home, initialScreen(sync, null, startNextWorkout = false))
        // In-progress workout resumes even without a Tile tap, and wins over it.
        val active = WatchActiveWorkout("Push Day", 1L, 0, 1, 60.0, 8, emptyList())
        assertEquals(Screen.Workout(push), initialScreen(sync, active, startNextWorkout = false))
        assertEquals(Screen.Workout(push), initialScreen(sync, active, startNextWorkout = true))
        // Active routine no longer synced: fall through to next/home.
        val orphan = active.copy(routineName = "Gone")
        assertEquals(Screen.Workout(pull), initialScreen(sync, orphan, startNextWorkout = true))
        assertEquals(Screen.Home, initialScreen(sync, orphan, startNextWorkout = false))
        // No routines at all: home, never crash.
        val empty = sync.copy(routines = emptyList())
        assertEquals(Screen.Home, initialScreen(empty, null, startNextWorkout = true))
    }

    @Test fun supersetPartnerGuidance() {
        assertEquals("Dumbbell Curl", supersetPartnerName(push, 0))
        assertNull(supersetPartnerName(push, 1)) // last partner in group
        assertNull(supersetPartnerName(push, 2)) // not a superset
        assertNull(supersetPartnerName(push, 99))
        assertNull(supersetPartnerName(pull, 0))
    }
}
