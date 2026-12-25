package be.industriaapp

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Starts the whole app and lets it load the real website. Run with LIVE_SITE=1; skipped otherwise. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-420dpi")
class LaunchTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule val rules: RuleChain = RuleChain
        .outerRule(TestRule { base, _ ->
            object : Statement() {
                override fun evaluate() {
                    assumeTrue(System.getenv("LIVE_SITE") == "1")
                    base.evaluate()
                }
            }
        })
        .around(compose)

    @OptIn(ExperimentalRoborazziApi::class)
    @Test fun `starts and refreshes`() {
        compose.onNodeWithText("Events").performClick()
        compose.waitUntil(60_000) {
            compose.onAllNodes(hasText("Updated today", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        captureScreenRoboImage("build/screens/live.png")
    }
}
