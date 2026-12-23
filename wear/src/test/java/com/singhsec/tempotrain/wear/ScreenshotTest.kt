package com.singhsec.tempotrain.wear

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w227dp-h227dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Before fun onlyWhenRecording() {
        Assume.assumeTrue("screenshot recording only",
            System.getProperty("roborazzi.test.record") == "true")
    }

    private fun shot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent(content)
        val file = File("../docs/screenshots/$name")
        file.parentFile?.mkdirs()
        compose.onRoot().captureRoboImage(file)
    }

    @Test fun watch01Home() = shot("watch-01-home.png") { ShotWatchHome() }
    @Test fun watch02Workout() = shot("watch-02-workout.png") { ShotWatchWorkout() }
    @Test fun watch03Rest() = shot("watch-03-rest.png") { ShotWatchRest() }
    @Test fun watch04Interval() = shot("watch-04-interval.png") { ShotWatchInterval() }
    @Test fun watch05Tile() = shot("watch-05-tile.png") { ShotWatchTile() }
}
