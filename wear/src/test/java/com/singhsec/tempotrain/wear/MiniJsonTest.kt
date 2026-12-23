package com.singhsec.tempotrain.wear

import com.singhsec.tempotrain.wear.data.MiniJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MiniJsonTest {
    private fun assertBad(json: String) {
        try {
            MiniJson.parse(json)
            fail("expected parse failure for: $json")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test fun parsesScalars() {
        assertEquals(true, MiniJson.parse("true"))
        assertEquals(false, MiniJson.parse(" false "))
        assertNull(MiniJson.parse("null"))
        assertEquals(42.0, MiniJson.parse("42"))
        assertEquals(-3.5, MiniJson.parse("-3.5"))
        assertEquals(1200.0, MiniJson.parse("1.2e3"))
        assertEquals(0.001, MiniJson.parse("1E-3"))
        assertEquals("hello", MiniJson.parse("\"hello\""))
        assertEquals("", MiniJson.parse("\"\""))
    }

    @Test fun parsesNestedObjectsAndArrays() {
        val root = MiniJson.parse(
            """{"name":"Push","items":[{"exercise":"Bench","sets":4},null,true],"empty":{},"list":[]}"""
        ) as Map<*, *>
        assertEquals("Push", root["name"])
        val items = root["items"] as List<*>
        assertEquals(3, items.size)
        assertEquals("Bench", (items[0] as Map<*, *>)["exercise"])
        assertEquals(4.0, (items[0] as Map<*, *>)["sets"])
        assertNull(items[1])
        assertEquals(true, items[2])
        assertEquals(emptyMap<String, Any?>(), root["empty"])
        assertEquals(emptyList<Any?>(), root["list"])
    }

    @Test fun duplicateKeysLastWins() {
        val root = MiniJson.parse("""{"streak":1,"streak":9}""") as Map<*, *>
        assertEquals(9.0, root["streak"])
    }

    @Test fun stringEscapes() {
        assertEquals("a\"b", MiniJson.parse("\"a\\\"b\""))
        assertEquals("a\\b", MiniJson.parse("\"a\\\\b\""))
        assertEquals("a/b", MiniJson.parse("\"a\\/b\""))
        assertEquals("a\nb\tc\rd", MiniJson.parse("\"a\\nb\\tc\\rd\""))
        assertEquals("Aé", MiniJson.parse("\"\\u0041\\u00e9\""))
        // Surrogate pair reassembles into the original character.
        assertEquals("🏋", MiniJson.parse("\"\\ud83c\\udfcb\""))
    }

    @Test fun rejectsMalformedInput() {
        listOf(
            "{", "[", """{"a"}""", """{"a":}""", """{"a":1,}""", "[1,]",
            "\"unterminated", "tru", "nulL", "nul", "{'a':1}", """{"a":1} extra""",
            "1 2", "-", "1e", "NaN", "Infinity", "@"
        ).forEach { assertBad(it) }
    }

    @Test fun rejectsBadUnicodeEscapes() {
        assertBad("\"\\u12\"")
        assertBad("\"\\uzzzz\"")
        assertBad("\"\\u004g\"")
        assertBad("\"\\u\"")
    }

    @Test fun rejectsExcessiveNestingAndSize() {
        assertBad("[".repeat(100) + "]".repeat(100))
        assertBad("[" + "1,".repeat(3_000_000) + "1]")
        // Moderate nesting still parses.
        assertTrue(MiniJson.parse("[".repeat(20) + "1" + "]".repeat(20)) is List<*>)
    }

    @Test fun emptyInputParsesAsNull() {
        assertNull(MiniJson.parse(""))
        assertNull(MiniJson.parse("   "))
    }
}
