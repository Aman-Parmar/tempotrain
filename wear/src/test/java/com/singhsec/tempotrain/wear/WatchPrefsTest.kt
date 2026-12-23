package com.singhsec.tempotrain.wear

import android.content.Context
import com.singhsec.tempotrain.wear.data.WatchPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WatchPrefsTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun clearPrefs() {
        context.getSharedPreferences("tempotrain_watch", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun payload(
        routines: String = """[{"name":"Push Day","dayLabel":"Day 1","items":[
            {"exercise":"Bench Press","sets":4,"repBottom":5,"repTop":8,
             "weightKg":60.5,"restSec":150,"superset":"A"}]}]""",
        extra: String = """"nextWorkout":"Push Day","streak":6,"isPro":true,"unit":"lb""""
    ): String = """{"routines":$routines,$extra}"""

    private fun itemPayload(item: String): String = payload(
        routines = """[{"name":"Push Day","items":[$item]}]""",
        extra = """"nextWorkout":"Push Day""""
    )

    @Test fun noSyncFallsBackToStarterRoutines() {
        val sync = WatchPrefs.load(context)
        assertFalse(sync.fromPhone)
        assertEquals("Push Day", sync.nextWorkout)
        assertEquals(0, sync.streak)
        assertFalse(sync.isPro)
        assertEquals("kg", sync.unit)
        assertEquals(listOf("Push Day", "Pull Day", "Leg Day"), sync.routines.map { it.name })
        assertTrue(sync.routines.all { it.items.isNotEmpty() })
        // Starter superset labels survive for the workout screen.
        assertEquals("A", sync.routines[0].items.last().superset)
    }

    @Test fun validPhonePayloadParsesFully() {
        WatchPrefs.saveSync(context, payload())
        val sync = WatchPrefs.load(context)
        assertTrue(sync.fromPhone)
        assertEquals("Push Day", sync.nextWorkout)
        assertEquals(6, sync.streak)
        assertTrue(sync.isPro)
        assertEquals("lb", sync.unit)
        val routine = sync.routines.single()
        assertEquals("Day 1", routine.dayLabel)
        val item = routine.items.single()
        assertEquals("Bench Press", item.exercise)
        assertEquals(4, item.sets)
        assertEquals(5, item.repBottom)
        assertEquals(8, item.repTop)
        assertEquals(60.5, item.weightKg, 0.0)
        assertEquals(150, item.restSec)
        assertEquals("A", item.superset)
    }

    @Test fun malformedPayloadsFallBackToStarter() {
        val bad = listOf(
            "", "not json", "{", """{"routines":""", """{"routines":[]}""",
            """[]""", "\"routines\"", "42", "null", "true",
            """{"routines":{}}""", """{"routines":[42,"x",null]}""",
            """{"routines":[{"name":"Empty","items":[]}]}""",
            """{"routines":[{"name":"Empty"}]}""",
            """{"routines":[{"name":"Empty","items":{}}]}""",
            payload() + " trailing"
        )
        for (json in bad) {
            assertNull("expected null for: $json", WatchPrefs.parseSync(json))
            context.getSharedPreferences("tempotrain_watch", Context.MODE_PRIVATE)
                .edit().putString("routines_json", json).commit()
            val sync = WatchPrefs.load(context)
            assertFalse("expected starter for: $json", sync.fromPhone)
            assertEquals("Push Day", sync.nextWorkout)
        }
    }

    @Test fun malformedSyncDoesNotOverwriteGoodRoutines() {
        WatchPrefs.saveSync(context, payload())
        WatchPrefs.saveSync(context, "{broken")
        WatchPrefs.saveSync(context, """{"routines":[]}""")
        val sync = WatchPrefs.load(context)
        assertTrue(sync.fromPhone)
        assertEquals(6, sync.streak)
    }

    @Test fun numericBoundsAreCoerced() {
        val sync = WatchPrefs.parseSync(itemPayload(
            """{"exercise":"Squat","sets":999,"repBottom":0,"repTop":9999,
                "weightKg":99999,"restSec":99999}"""
        ))!!
        val item = sync.routines.single().items.single()
        assertEquals(20, item.sets)
        assertEquals(1, item.repBottom)
        assertEquals(200, item.repTop)
        assertEquals(2000.0, item.weightKg, 0.0)
        assertEquals(3600, item.restSec)

        val low = WatchPrefs.parseSync(itemPayload(
            """{"exercise":"Squat","sets":0,"repBottom":-4,"repTop":-1,
                "weightKg":-50,"restSec":-30}"""
        ))!!.routines.single().items.single()
        assertEquals(1, low.sets)
        assertEquals(1, low.repBottom)
        assertEquals(1, low.repTop)
        assertEquals(0.0, low.weightKg, 0.0)
        assertEquals(0, low.restSec)
    }

    @Test fun repTopBelowRepBottomIsRaisedToBottom() {
        val item = WatchPrefs.parseSync(itemPayload(
            """{"exercise":"Row","sets":3,"repBottom":12,"repTop":8}"""
        ))!!.routines.single().items.single()
        assertEquals(12, item.repBottom)
        assertEquals(12, item.repTop)
    }

    @Test fun missingFieldsUseDefaults() {
        val item = WatchPrefs.parseSync(itemPayload("{}"))!!
            .routines.single().items.single()
        assertEquals("Exercise", item.exercise)
        assertEquals(3, item.sets)
        assertEquals(8, item.repBottom)
        assertEquals(12, item.repTop)
        assertEquals(20.0, item.weightKg, 0.0)
        assertEquals(90, item.restSec)
        assertEquals("", item.superset)
    }

    @Test fun nonFiniteAndNonNumericFieldsUseDefaults() {
        val item = WatchPrefs.parseSync(itemPayload(
            """{"exercise":"Row","sets":"many","repBottom":true,"repTop":null,
                "weightKg":1e999,"restSec":[90]}"""
        ))!!.routines.single().items.single()
        assertEquals(3, item.sets)
        assertEquals(8, item.repBottom)
        assertEquals(12, item.repTop)
        assertEquals(20.0, item.weightKg, 0.0)
        assertEquals(90, item.restSec)
    }

    @Test fun numericStringsAndFractionsParse() {
        val item = WatchPrefs.parseSync(itemPayload(
            """{"exercise":"Row","sets":"4","repBottom":5.9,"repTop":"8",
                "weightKg":"62.5","restSec":"120"}"""
        ))!!.routines.single().items.single()
        assertEquals(4, item.sets)
        assertEquals(5, item.repBottom)
        assertEquals(8, item.repTop)
        assertEquals(62.5, item.weightKg, 0.0)
        assertEquals(120, item.restSec)
    }

    @Test fun blankAndNonStringLabelsUseDefaults() {
        val sync = WatchPrefs.parseSync(payload(
            routines = """[{"name":"   ","dayLabel":7,"items":[
                {"exercise":"","superset":{"group":"A"}},
                {"exercise":42,"superset":null}]}]""",
            extra = """"nextWorkout":"Push Day""""
        ))!!
        val routine = sync.routines.single()
        assertEquals("Workout", routine.name)
        assertEquals("", routine.dayLabel)
        assertEquals("Exercise", routine.items[0].exercise)
        assertEquals("", routine.items[0].superset)
        assertEquals("Exercise", routine.items[1].exercise)
        assertEquals("Workout", sync.nextWorkout)
    }

    @Test fun labelsAreTrimmed() {
        val sync = WatchPrefs.parseSync(payload(
            routines = """[{"name":"  Push Day  ","dayLabel":" Day 1 ","items":[
                {"exercise":" Bench Press ","superset":" A "}]}]""",
            extra = """"nextWorkout":" Push Day """"
        ))!!
        assertEquals("Push Day", sync.routines.single().name)
        assertEquals("Day 1", sync.routines.single().dayLabel)
        assertEquals("Bench Press", sync.routines.single().items.single().exercise)
        assertEquals("A", sync.routines.single().items.single().superset)
        assertEquals("Push Day", sync.nextWorkout)
    }

    @Test fun blankMissingOrUnmatchedNextUsesFirstRoutine() {
        for (extra in listOf(
            """"nextWorkout":""""",
            """"nextWorkout":"   """",
            """"nextWorkout":null""",
            """"nextWorkout":42""",
            """"nextWorkout":"Rest Day"""",
            """"streak":1"""
        )) {
            val sync = WatchPrefs.parseSync(payload(extra = extra))!!
            assertEquals("extra=$extra", "Push Day", sync.nextWorkout)
        }
    }

    @Test fun nextWorkoutSelectsMatchingRoutine() {
        val sync = WatchPrefs.parseSync(payload(
            routines = """[
                {"name":"Push Day","items":[{"exercise":"Bench"}]},
                {"name":"Leg Day","items":[{"exercise":"Squat"}]}]""",
            extra = """"nextWorkout":"Leg Day""""
        ))!!
        assertEquals("Leg Day", sync.nextWorkout)
        assertEquals(2, sync.routines.size)
    }

    @Test fun streakIsClamped() {
        assertEquals(0, WatchPrefs.parseSync(payload(extra = """"streak":-3"""))!!.streak)
        assertEquals(0, WatchPrefs.parseSync(payload(extra = """"streak":"x""""))!!.streak)
        assertEquals(0, WatchPrefs.parseSync(payload(extra = """"isPro":false"""))!!.streak)
        assertEquals(3650, WatchPrefs.parseSync(payload(extra = """"streak":999999"""))!!.streak)
        assertEquals(6, WatchPrefs.parseSync(payload(extra = """"streak":6.9"""))!!.streak)
    }

    @Test fun isProRequiresRealBooleanTrue() {
        assertTrue(WatchPrefs.parseSync(payload(extra = """"isPro":true"""))!!.isPro)
        assertFalse(WatchPrefs.parseSync(payload(extra = """"isPro":false"""))!!.isPro)
        assertFalse(WatchPrefs.parseSync(payload(extra = """"isPro":"true""""))!!.isPro)
        assertFalse(WatchPrefs.parseSync(payload(extra = """"isPro":1"""))!!.isPro)
        assertFalse(WatchPrefs.parseSync(payload(extra = """"streak":0"""))!!.isPro)
    }

    @Test fun unitNormalization() {
        assertEquals("lb", WatchPrefs.parseSync(payload(extra = """"unit":"lb""""))!!.unit)
        assertEquals("lb", WatchPrefs.parseSync(payload(extra = """"unit":" LB """"))!!.unit)
        assertEquals("kg", WatchPrefs.parseSync(payload(extra = """"unit":"kg""""))!!.unit)
        assertEquals("kg", WatchPrefs.parseSync(payload(extra = """"unit":"stone""""))!!.unit)
        assertEquals("kg", WatchPrefs.parseSync(payload(extra = """"unit":7"""))!!.unit)
        assertEquals("kg", WatchPrefs.parseSync(payload(extra = """"streak":0"""))!!.unit)
    }

    @Test fun duplicateRoutinesAndItemsAreKept() {
        val routine = """{"name":"Push Day","items":[{"exercise":"Bench"},{"exercise":"Bench"}]}"""
        val sync = WatchPrefs.parseSync(payload(
            routines = "[$routine,$routine]",
            extra = """"nextWorkout":"Push Day""""
        ))!!
        assertEquals(2, sync.routines.size)
        assertEquals(2, sync.routines[0].items.size)
    }

    @Test fun hugePayloadCountsAndLabelsAreCapped() {
        val item = """{"exercise":"${"E".repeat(200)}"}"""
        val routine = """{"name":"${"R".repeat(200)}","items":[${List(150) { item }.joinToString(",")}]}"""
        val sync = WatchPrefs.parseSync(payload(
            routines = "[${List(60) { routine }.joinToString(",")}]",
            extra = """"nextWorkout":"x""""
        ))!!
        assertEquals(50, sync.routines.size)
        assertEquals(100, sync.routines[0].items.size)
        assertEquals(80, sync.routines[0].name.length)
        assertEquals(80, sync.routines[0].items[0].exercise.length)
        assertEquals(sync.routines[0].name, sync.nextWorkout)
    }

    @Test fun emptyRoutinesAreFilteredButValidOnesKept() {
        val sync = WatchPrefs.parseSync(payload(
            routines = """[
                {"name":"Empty","items":[]},
                {"name":"Push Day","items":[{"exercise":"Bench"}]},
                "junk", 42, null]""",
            extra = """"nextWorkout":"Push Day""""
        ))!!
        assertEquals(listOf("Push Day"), sync.routines.map { it.name })
    }

    @Test fun heartRatePrefDefaultsOffAndPersists() {
        assertFalse(WatchPrefs.heartRateEnabled(context))
        WatchPrefs.setHeartRateEnabled(context, true)
        assertTrue(WatchPrefs.heartRateEnabled(context))
        WatchPrefs.setHeartRateEnabled(context, false)
        assertFalse(WatchPrefs.heartRateEnabled(context))
    }

    @Test fun prefsStoreOnlySyncJsonAndHrToggle() {
        // HR values are never persisted: the only keys ever written are the
        // routines payload and the on/off toggle.
        WatchPrefs.saveSync(context, payload())
        WatchPrefs.setHeartRateEnabled(context, true)
        val keys = context.getSharedPreferences("tempotrain_watch", Context.MODE_PRIVATE)
            .all.keys
        assertEquals(setOf("routines_json", "hr_enabled"), keys)
        assertNotNull(WatchPrefs.routinesJson(context))
    }
}
