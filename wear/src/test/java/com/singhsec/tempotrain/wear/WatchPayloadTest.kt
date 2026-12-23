package com.singhsec.tempotrain.wear

import com.singhsec.tempotrain.wear.complication.complicationDescription
import com.singhsec.tempotrain.wear.complication.complicationShortText
import com.singhsec.tempotrain.wear.data.MiniJson
import com.singhsec.tempotrain.wear.data.WatchWorkout
import com.singhsec.tempotrain.wear.domain.IntervalConfig
import com.singhsec.tempotrain.wear.health.isHrAvailable
import com.singhsec.tempotrain.wear.health.sanitizeBpm
import com.singhsec.tempotrain.wear.sync.sessionId
import com.singhsec.tempotrain.wear.tile.tileStreakLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class WatchPayloadTest {

    @Test fun jsonQuoteEscapesSpecials() {
        assertEquals("\"plain\"", jsonQuote("plain"))
        assertEquals("\"\"", jsonQuote(""))
        assertEquals("\"a\\\"b\"", jsonQuote("a\"b"))
        assertEquals("\"a\\\\b\"", jsonQuote("a\\b"))
        assertEquals("\"a\\nb\\rc\\td\"", jsonQuote("a\nb\rc\td"))
        assertEquals("\"\\u0001\\u001f\"", jsonQuote("\u0001\u001f"))
        // Non-ASCII passes through unescaped.
        assertEquals("\"🏋 café\"", jsonQuote("🏋 café"))
    }

    @Test fun jsonQuoteRoundTripsThroughMiniJson() {
        val tricky = "Quote \" backslash \\ newline \n tab \t emoji 🏋 control \u0001"
        assertEquals(tricky, MiniJson.parse(jsonQuote(tricky)))
    }

    @Test fun quotingAndTrimNumIgnoreDeviceLocale() {
        val previous = Locale.getDefault()
        try {
            // Arabic-Indic digits / comma decimals must not corrupt JSON or labels.
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            assertEquals("\"\\u001f\"", jsonQuote("\u001f"))
            assertEquals("60.5", trimNum(60.5))
            Locale.setDefault(Locale.GERMANY)
            assertEquals("60.5", trimNum(60.5))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test fun buildPayloadShapeAndValues() {
        val payload = buildPayload(
            name = "Push \"Day\"",
            startedAt = 1_000L,
            sets = listOf(
                LoggedSet("Bench Press", 1, 60.0, 8, completedAt = 2_000L),
                LoggedSet("Bench Press", 2, 62.5, 7, completedAt = 3_000L)
            ),
            id = "abc-123",
            endedAt = 4_000L
        )
        val root = MiniJson.parse(payload) as Map<*, *>
        assertEquals(setOf("id", "name", "startedAt", "endedAt", "sets"), root.keys)
        assertEquals("abc-123", root["id"])
        assertEquals("Push \"Day\"", root["name"])
        assertEquals(1000.0, root["startedAt"])
        assertEquals(4000.0, root["endedAt"])
        val sets = root["sets"] as List<*>
        assertEquals(2, sets.size)
        val first = sets[0] as Map<*, *>
        assertEquals(
            setOf("exercise", "set", "weightKg", "reps", "completedAt"), first.keys
        )
        assertEquals("Bench Press", first["exercise"])
        assertEquals(1.0, first["set"])
        assertEquals(60.0, first["weightKg"])
        assertEquals(8.0, first["reps"])
        assertEquals(2000.0, first["completedAt"])
        assertEquals(62.5, (sets[1] as Map<*, *>)["weightKg"])
    }

    @Test fun buildPayloadSanitizesSetValues() {
        val payload = buildPayload(
            "Push", 0L,
            listOf(
                LoggedSet("Bench", 0, Double.NaN, -5, completedAt = 1L),
                LoggedSet("Bench", 2, Double.POSITIVE_INFINITY, 99_999, completedAt = 2L),
                LoggedSet("Bench", 3, 99_999.0, 5, completedAt = 3L)
            ),
            id = "x", endedAt = 4L
        )
        // Must stay valid JSON (no NaN/Infinity literals) with bounded values.
        val sets = (MiniJson.parse(payload) as Map<*, *>)["sets"] as List<*>
        val first = sets[0] as Map<*, *>
        assertEquals(1.0, first["set"])
        assertEquals(0.0, first["weightKg"])
        assertEquals(0.0, first["reps"])
        val second = sets[1] as Map<*, *>
        assertEquals(0.0, second["weightKg"])
        assertEquals(1000.0, second["reps"])
        assertEquals(2000.0, (sets[2] as Map<*, *>)["weightKg"])
    }

    @Test fun buildPayloadWithNoSetsAndDefaultId() {
        val root = MiniJson.parse(buildPayload("Push", 5L, emptyList())) as Map<*, *>
        assertEquals(emptyList<Any?>(), root["sets"])
        val id = root["id"] as String
        assertTrue(id.isNotBlank())
        // Default ids are unique per session so the phone can dedupe safely.
        val other = MiniJson.parse(buildPayload("Push", 5L, emptyList())) as Map<*, *>
        assertFalse(id == other["id"])
    }

    @Test fun intervalPayloadAmrapCountsRounds() {
        val payload = buildIntervalPayload(
            IntervalConfig("AMRAP 12", 720, 0, 1, amrap = true),
            startedAt = 100L, amrapRounds = 9, id = "amrap-1", endedAt = 200L
        )
        val root = MiniJson.parse(payload) as Map<*, *>
        assertEquals(setOf("id", "name", "startedAt", "endedAt", "sets"), root.keys)
        assertEquals("AMRAP 12", root["name"])
        val set = (root["sets"] as List<*>).single() as Map<*, *>
        assertEquals("AMRAP 12", set["exercise"])
        assertEquals(1.0, set["set"])
        assertEquals(0.0, set["weightKg"])
        assertEquals(9.0, set["reps"])
        assertEquals(200.0, set["completedAt"])
    }

    @Test fun intervalPayloadNonAmrapCountsRoundsPlanned() {
        val root = MiniJson.parse(buildIntervalPayload(
            IntervalConfig("Tabata Classic", 20, 10, 8),
            startedAt = 100L, amrapRounds = 99, id = "t-1", endedAt = 200L
        )) as Map<*, *>
        val set = (root["sets"] as List<*>).single() as Map<*, *>
        assertEquals(8.0, set["reps"])
    }

    @Test fun payloadsCarryNoHeartRateFields() {
        val payloads = listOf(
            buildPayload("Push", 0L, listOf(LoggedSet("Bench", 1, 60.0, 8, 1L)), "a", 2L),
            buildIntervalPayload(IntervalConfig("AMRAP 12", 720, 0, 1, amrap = true), 0L, 3, "b", 2L)
        )
        for (payload in payloads) {
            val lower = payload.lowercase()
            assertFalse(lower.contains("heart"))
            assertFalse(lower.contains("bpm"))
            assertFalse(lower.contains("\"hr\""))
        }
        // Neither the Room entity nor the in-memory set model has an HR field.
        for (type in listOf(WatchWorkout::class.java, LoggedSet::class.java)) {
            val fields = type.declaredFields.map { it.name.lowercase() }
            assertTrue("$type fields: $fields",
                fields.none { it.contains("heart") || it.contains("bpm") || it == "hr" })
        }
    }

    @Test fun displayWeightConversion() {
        assertEquals(60.0, displayWeight(60.0, "kg"), 0.0)
        assertEquals(60.0, displayWeight(60.0, "stone"), 0.0)
        assertEquals(0.0, displayWeight(0.0, "lb"), 0.0)
        assertEquals(100.0, displayWeight(45.359237, "lb"), 0.001)
        assertEquals(220.462, displayWeight(100.0, "lb"), 0.001)
        assertEquals(0.0, displayWeight(Double.NaN, "kg"), 0.0)
        assertEquals(0.0, displayWeight(Double.POSITIVE_INFINITY, "lb"), 0.0)
    }

    @Test fun trimNumFormatting() {
        assertEquals("0", trimNum(0.0))
        assertEquals("0", trimNum(-0.0))
        assertEquals("60", trimNum(60.0))
        assertEquals("60.5", trimNum(60.5))
        assertEquals("60.0", trimNum(60.04))
        assertEquals("60.1", trimNum(60.06))
        assertEquals("-1.5", trimNum(-1.5))
        assertEquals("0", trimNum(Double.NaN))
        assertEquals("0", trimNum(Double.POSITIVE_INFINITY))
        assertEquals("220.5", trimNum(displayWeight(100.0, "lb")))
    }

    @Test fun sessionIdExtractionAndFallback() {
        assertEquals("abc-123", sessionId("""{"id":"abc-123","name":"Push"}""", 99L))
        assertEquals("abc_1.2", sessionId("""{"id" : "abc_1.2"}""", 99L))
        assertEquals("w99", sessionId("""{"name":"Push"}""", 99L))
        assertEquals("w99", sessionId("", 99L))
        assertEquals("w99", sessionId("not json", 99L))
        // Path-unsafe ids must not become nested/escaping DataItem paths.
        assertEquals("w99", sessionId("""{"id":"a/b"}""", 99L))
        assertEquals("w99", sessionId("""{"id":".."}""", 99L))
        assertEquals("w99", sessionId("""{"id":"."}""", 99L))
        assertEquals("w99", sessionId("""{"id":"a b"}""", 99L))
        assertEquals("w99", sessionId("""{"id":"${"a".repeat(129)}"}""", 99L))
        assertEquals("a".repeat(128), sessionId("""{"id":"${"a".repeat(128)}"}""", 99L))
    }

    @Test fun tileAndComplicationLabels() {
        assertEquals("READY TO TRAIN", tileStreakLabel(0))
        assertEquals("READY TO TRAIN", tileStreakLabel(-2))
        assertEquals("1-DAY STREAK", tileStreakLabel(1))
        assertEquals("6-DAY STREAK", tileStreakLabel(6))

        assertEquals("Push Day", complicationShortText("Push Day"))
        assertEquals("TempoTrain", complicationShortText(""))
        assertEquals("TempoTrain", complicationShortText("   "))
        assertEquals("Very Long Ro", complicationShortText("Very Long Routine Name"))
        // A surrogate pair straddling the cap is dropped, not split.
        assertEquals("12345678901", complicationShortText("12345678901🏋x"))
        assertEquals("Next workout Push Day", complicationDescription("Push Day", 0))
        assertEquals("Next workout Push Day", complicationDescription("Push Day", -1))
        assertEquals(
            "Next workout Push Day, 6 day streak",
            complicationDescription("Push Day", 6)
        )
        assertEquals("Next workout TempoTrain", complicationDescription("", 0))
    }

    @Test fun heartRateSanitizationAndAvailability() {
        assertEquals(118, sanitizeBpm(118.9))
        assertEquals(20, sanitizeBpm(20.0))
        assertEquals(250, sanitizeBpm(250.9))
        assertNull(sanitizeBpm(19.9))
        assertNull(sanitizeBpm(251.0))
        assertNull(sanitizeBpm(0.0))
        assertNull(sanitizeBpm(-80.0))
        assertNull(sanitizeBpm(Double.NaN))
        assertNull(sanitizeBpm(Double.POSITIVE_INFINITY))

        assertTrue(isHrAvailable("AVAILABLE"))
        assertFalse(isHrAvailable("UNAVAILABLE"))
        assertFalse(isHrAvailable("ACQUIRING"))
        assertFalse(isHrAvailable("UNKNOWN"))
        assertFalse(isHrAvailable(""))
    }

    @Test fun intervalPresetsAreSane() {
        val names = intervalPresets.map { it.name }
        assertEquals(
            listOf("Tabata Classic", "Tabata ×2 Sets", "EMOM 10", "EMOM 20",
                "AMRAP 12", "HIIT 40/20", "Sprint 30/30"),
            names
        )
        val tabata = intervalPresets[0]
        assertEquals(20, tabata.workSec); assertEquals(10, tabata.restSec)
        assertEquals(8, tabata.rounds); assertFalse(tabata.amrap)
        val tabataSets = intervalPresets[1]
        assertEquals(2, tabataSets.sets); assertEquals(60, tabataSets.setRestSec)
        val emom = intervalPresets[2]
        assertEquals(40, emom.workSec); assertEquals(20, emom.restSec); assertEquals(10, emom.rounds)
        val amrap = intervalPresets[4]
        assertTrue(amrap.amrap); assertEquals(720, amrap.workSec); assertEquals(0, amrap.restSec)
        for (preset in intervalPresets) {
            assertTrue(preset.workSec > 0)
            assertTrue(preset.restSec >= 0)
            assertTrue(preset.rounds >= 1)
            assertTrue(preset.sets >= 1)
            assertTrue(preset.prepareSec > 0)
        }
    }
}
