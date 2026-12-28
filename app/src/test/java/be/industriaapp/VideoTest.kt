package be.industriaapp

import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ApplicationProvider
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.VideoStream
import be.industriaapp.ui.IndustriaTheme
import be.industriaapp.ui.VideoScreen
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w800dp-h360dp-land-xhdpi")
class VideoTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val watched = Watched(ApplicationProvider.getApplicationContext())
    private val chosen = mutableListOf<String>()

    private fun show(recording: Boolean, load: suspend () -> List<VideoStream>) = compose.setContent {
        IndustriaTheme(true) {
            VideoScreen(
                "Example lecture, week 1", load, watched, "video", small = false, onPlaying = { _, _, _ -> }, onFullScreen = { chosen += "full $it" },
                onClose = { chosen += "close" }, onLogin = { chosen += "login" }, onDownload = { chosen += "download"; Unit }.takeIf { !recording },
                onWebsite = { chosen += "website"; Unit }.takeIf { recording }, onSmall = { chosen += "small" },
            )
        }
    }

    private fun View.player(): PlayerView? = this as? PlayerView ?: (this as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { group.getChildAt(it).player() } }

    @Test fun `goes on where the student stopped`() {
        val minute = 60_000L
        watched.stopped("video", 30 * minute, 90 * minute)
        assertEquals(30 * minute, watched.position("video"))
        // Without a length, it hasn't loaded yet.
        watched.stopped("video", 0, -1)
        assertEquals(30 * minute, watched.position("video"))
        watched.stopped("video", 89 * minute, 90 * minute)
        assertEquals(0, watched.position("video"))
        watched.stopped("other", 5_000, 90 * minute)
        assertEquals(0, watched.position("other"))
        watched.speed = 1.5f
        watched.clear()
        assertEquals(1f, watched.speed)
    }

    @Test fun `has the buttons of a media player`() {
        watched.speed = 1.5f
        watched.stopped("video", 600_000, 5_400_000)
        show(recording = true) { listOf(VideoStream("https://localhost:1/a.mp4", null)) }
        compose.waitForIdle()
        val view = compose.activity.window.decorView.player()!!
        val player = view.player!!
        assertEquals(1.5f, player.playbackParameters.speed)
        assertEquals(600_000, player.currentPosition)
        compose.runOnUiThread { view.showController() }
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/video.png")
        compose.onNodeWithText("Example lecture, week 1").assertIsDisplayed()
        compose.onNodeWithContentDescription("Small window").performClick()
        compose.onNodeWithContentDescription("Open it in the browser").performClick()
        compose.onNodeWithContentDescription("Close").performClick()
        assertEquals(listOf("small", "website", "close"), chosen)

        // Tapping the left side twice goes back.
        fun tap(at: Long) = compose.runOnUiThread {
            for ((action, time) in listOf(MotionEvent.ACTION_DOWN to at, MotionEvent.ACTION_UP to at + 20)) view.dispatchTouchEvent(MotionEvent.obtain(at, time, action, view.width * 0.2f, view.height * 0.3f, 0))
        }
        val now = android.os.SystemClock.uptimeMillis()
        tap(now)
        tap(now + 100)
        assertEquals(590_000, player.currentPosition)
    }

    @Test fun `offers another way when a video doesn't play`() {
        show(recording = false) { chosen += "load"; throw java.io.IOException() }
        compose.onNodeWithText("Try again").performClick()
        compose.onNodeWithText("Download and open it").performClick()
        assertEquals(listOf("load", "load", "download"), chosen)
        captureScreenRoboImage("build/screens/video-failed.png")
    }

    @Test fun `asks to log in`() {
        show(recording = false) { throw NotSignedIn() }
        compose.waitForIdle()
        assertEquals(listOf("login"), chosen)
    }
}
