package be.industriaapp

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import be.industriaapp.data.CalendarSource
import be.industriaapp.data.Store
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Starts the whole app like a phone does, with a timetable already stored. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class LaunchTest {
    @get:Rule val compose = createEmptyComposeRule()

    /** Phones refuse the refresh job without it and close the app. Robolectric doesn't, so the test above can't notice. */
    @Test fun `has the permission that its refresh job needs`() {
        val app = ApplicationProvider.getApplicationContext<android.content.Context>()
        val asked = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
        assertTrue(Manifest.permission.ACCESS_NETWORK_STATE in asked)
    }

    @Test fun `opens with a stored timetable`() {
        val store = Store(ApplicationProvider.getApplicationContext())
        val format = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
        val start = LocalDateTime.now().plusHours(1)
        store.setLink(CalendarSource.TIMETABLE, "https://example.invalid/timetable.ics")
        store.setFeed(
            CalendarSource.TIMETABLE,
            "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:test\r\nBEGIN:VEVENT\r\nUID:1\r\nDTSTAMP:20260101T000000Z\r\n" +
                "DTSTART:${start.format(format)}\r\nDTEND:${start.plusHours(1).format(format)}\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n",
        )
        ActivityScenario.launch(MainActivity::class.java).use {
            // A new student sees the walkthrough first, and only once.
            compose.onNodeWithText("Skip").performClick()
            compose.onNodeWithText("Agenda").assertExists()
            assertTrue(store.settings.toured)
        }
    }
}
