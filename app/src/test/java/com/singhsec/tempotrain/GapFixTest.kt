package com.singhsec.tempotrain

import com.singhsec.tempotrain.domain.Planning
import com.singhsec.tempotrain.ui.PlannedSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Gap fixes: routine rename cleaning + superset alternating guidance. */
class GapFixTest {

    @Test fun routineRenameCleaning() {
        assertEquals("Push Day", Planning.cleanedRoutineName("  Push Day  "))
        assertNull(Planning.cleanedRoutineName(""))
        assertNull(Planning.cleanedRoutineName("   "))
        assertEquals(80, Planning.cleanedRoutineName("x".repeat(200))!!.length)
        assertEquals("Day 1", Planning.cleanedDayLabel("  Day 1 "))
        assertEquals("", Planning.cleanedDayLabel("   "))
        assertEquals(40, Planning.cleanedDayLabel("y".repeat(100)).length)
    }

    private fun supersetSets(): List<PlannedSet> = listOf(
        PlannedSet("Bench Press", 1, 60.0, 8, supersetGroup = "A"),
        PlannedSet("Bench Press", 2, 60.0, 8, supersetGroup = "A"),
        PlannedSet("Dumbbell Curl", 1, 12.5, 10, supersetGroup = "A"),
        PlannedSet("Dumbbell Curl", 2, 12.5, 10, supersetGroup = "A"),
        PlannedSet("Squat", 1, 80.0, 5)
    )

    @Test fun supersetPromptAlternatesPartners() {
        val sets = supersetSets()
        assertEquals("Superset A · A1 next: Bench Press", Planning.supersetPrompt(sets))
        sets[0].done = true
        // Bench set 2 is first undone in list order; prompt still tracks it,
        // and partner-next points at Curl set 1 for the completed round.
        assertEquals("Dumbbell Curl", Planning.supersetPartnerNext(sets, sets[0]))
        sets[2].done = true
        assertNull(Planning.supersetPartnerNext(sets, sets[2]))
        assertEquals("Superset A · A1 next: Bench Press", Planning.supersetPrompt(sets))
        sets[1].done = true
        assertEquals("Superset A · A2 next: Dumbbell Curl", Planning.supersetPrompt(sets))
        sets[3].done = true
        assertNull(Planning.supersetPrompt(sets)) // Squat is not a superset
    }

    @Test fun supersetPartnerNextEdges() {
        val sets = supersetSets()
        // Warmups and non-superset sets never trigger partner guidance.
        val warmup = PlannedSet("Bench Press", 1, 20.0, 10, warmup = true, supersetGroup = "A")
        assertNull(Planning.supersetPartnerNext(sets, warmup))
        assertNull(Planning.supersetPartnerNext(sets, sets[4]))
        // Single-exercise group: no prompt.
        val solo = listOf(PlannedSet("Curl", 1, 10.0, 10, supersetGroup = "B"))
        assertNull(Planning.supersetPrompt(solo))
        assertNull(Planning.supersetPrompt(emptyList()))
    }
}
