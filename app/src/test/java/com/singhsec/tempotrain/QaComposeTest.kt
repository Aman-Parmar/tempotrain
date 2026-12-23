package com.singhsec.tempotrain

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.singhsec.tempotrain.ui.ChipRow
import com.singhsec.tempotrain.ui.EmptyState
import com.singhsec.tempotrain.ui.LockCard
import com.singhsec.tempotrain.ui.NumberStepper
import com.singhsec.tempotrain.ui.ProBadge
import com.singhsec.tempotrain.ui.Readout
import com.singhsec.tempotrain.ui.SetSegments
import com.singhsec.tempotrain.ui.TempoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Exhaustive QA: interactive Compose components (phone). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi")
class QaComposeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun lockCardUnlockClick() {
        var clicks = 0
        compose.setContent {
            TempoTheme {
                LockCard("Charts & PRs", "Volume charts.", onUnlock = { clicks++ })
            }
        }
        compose.onNodeWithText("CHARTS & PRS").assertIsDisplayed()
        compose.onNodeWithText("PRO").assertIsDisplayed()
        compose.onNodeWithContentDescription("See TempoTrain Pro").performClick()
        assertEquals(1, clicks)
    }

    @Test fun chipRowSelection() {
        var selected = "kg"
        compose.setContent {
            TempoTheme {
                ChipRow(listOf("kg", "lb"), selected) { selected = it }
            }
        }
        compose.onNodeWithContentDescription("lb").performClick()
        assertEquals("lb", selected)
    }

    @Test fun numberStepperButtons() {
        var value = 3
        compose.setContent {
            TempoTheme {
                NumberStepper("Sets", "$value", { value-- }, { value++ })
            }
        }
        compose.onNodeWithContentDescription("Increase Sets").performClick()
        assertEquals(4, value)
        compose.onNodeWithContentDescription("Decrease Sets").performClick()
        assertEquals(3, value)
    }

    @Test fun emptyStateActionAndReadouts() {
        var clicks = 0
        compose.setContent {
            TempoTheme {
                EmptyState("No history yet", "Finished sessions land here.",
                    actionLabel = "Start", onAction = { clicks++ })
                Readout("Streak", "6", "days")
                ProBadge()
                SetSegments(done = 2, total = 5)
            }
        }
        compose.onNodeWithText("NO HISTORY YET").assertIsDisplayed()
        compose.onNodeWithContentDescription("Start").performClick()
        assertEquals(1, clicks)
        compose.onNodeWithContentDescription("2 of 5 sets done").assertExists()
    }
}
