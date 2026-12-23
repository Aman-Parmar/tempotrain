package com.singhsec.tempotrain

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.singhsec.tempotrain.ui.ShotIntervals
import com.singhsec.tempotrain.ui.ShotDataTrust
import com.singhsec.tempotrain.ui.ShotOnboarding
import com.singhsec.tempotrain.ui.ShotTodayLight
import com.singhsec.tempotrain.ui.ShotIntervalPlayer
import com.singhsec.tempotrain.ui.ShotPaywall
import com.singhsec.tempotrain.ui.ShotProgress
import com.singhsec.tempotrain.ui.ShotRoutineDetail
import com.singhsec.tempotrain.ui.ShotSession
import com.singhsec.tempotrain.ui.ShotToday
import com.singhsec.tempotrain.ui.ShotTools
import com.singhsec.tempotrain.ui.ShotPrStreak
import com.singhsec.tempotrain.ui.ShotTodayLargeText
import com.singhsec.tempotrain.ui.ShotWatchOnPhone
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Roborazzi screenshots with seeded fictional data.
 * Runs only under recordRoborazziDebug (roborazzi.test.record=true);
 * normal unit-test runs skip so they stay fast and deterministic.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi") // 1080x1920, Play 9:16
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Before fun onlyWhenRecording() {
        Assume.assumeTrue(
            "screenshot recording only",
            System.getProperty("roborazzi.test.record") == "true"
        )
    }

    private fun shot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent(content)
        val file = File("../docs/screenshots/$name")
        file.parentFile?.mkdirs()
        compose.onRoot().captureRoboImage(file)
    }

    @Test fun phone01Today() = shot("phone-01-today.png") { ShotToday() }
    @Test fun phone02Session() = shot("phone-02-session.png") { ShotSession() }
    @Test fun phone03Routine() = shot("phone-03-routine.png") { ShotRoutineDetail() }
    @Test fun phone04Intervals() = shot("phone-04-intervals.png") { ShotIntervals() }
    @Test fun phone05IntervalPlayer() = shot("phone-05-interval-player.png") { ShotIntervalPlayer() }
    @Test fun phone06Progress() = shot("phone-06-progress.png") { ShotProgress() }
    @Test fun phone07Tools() = shot("phone-07-tools.png") { ShotTools() }
    @Test fun phone08Paywall() = shot("phone-08-paywall.png") { ShotPaywall() }
    @Test fun phone09Onboarding() = shot("phone-09-onboarding.png") { ShotOnboarding() }
    @Test fun phone10TodayLight() = shot("phone-10-today-light.png") { ShotTodayLight() }
    @Test fun phone11DataTrust() = shot("phone-11-data-trust.png") { ShotDataTrust() }
    @Test fun phone12WatchOnPhone() = shot("phone-12-watch-on-phone.png") { ShotWatchOnPhone() }
    @Test fun phone13PrStreak() = shot("phone-13-pr-streak.png") { ShotPrStreak() }
    @Test fun phone14TodayLargeText() = shot("phone-14-today-large-text.png") { ShotTodayLargeText() }
}
