package be.industriaapp

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.Application
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import be.industriaapp.ui.clock
import be.industriaapp.data.CalendarEntry
import be.industriaapp.data.CalendarSource
import be.industriaapp.data.HomeSection
import be.industriaapp.data.PersonalItem
import be.industriaapp.data.Plan
import be.industriaapp.data.PlanKind
import be.industriaapp.data.Settings
import be.industriaapp.data.Shift
import be.industriaapp.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlanTest {
    @Test fun followsThePhonesLanguage() {
        val phone = java.util.Locale.getDefault()
        try {
            for ((locale, code) in listOf("nl-BE" to "nl", "fr-FR" to "fr", "en-US" to "en", "de-DE" to "en")) {
                java.util.Locale.setDefault(java.util.Locale.forLanguageTag(locale))
                Lang.use(null)
                assertEquals(code, Lang.code)
            }
            Lang.use("fr")
            assertEquals("fr", Lang.code)
        } finally {
            java.util.Locale.setDefault(phone)
            Lang.use("en")
        }
    }

    private val now = LocalDateTime.of(2027, 2, 9, 8, 0)
    private val lesson = CalendarEntry("Example class", now.plusHours(1), now.plusHours(3), "GT 03", CalendarSource.TIMETABLE)
    private val past = lesson.copy(title = "Past class", start = now.minusHours(3), end = now.minusHours(1))
    private val shift = Shift("Example shift", now.plusDays(1), now.plusDays(1).plusHours(2), null)
    private val training = PersonalItem(1, "Training", now.minusDays(7).plusHours(10), now.minusDays(7).plusHours(11), weekly = true)
    private val items = Plan.items(listOf(past, lesson), listOf(shift), listOf(training), emptyList(), now)

    @Test fun `lists what is still to come`() {
        assertEquals(listOf("Example class", "Training", "Example shift", "Training"), items.map { it.title })
    }

    @Test fun `gives reminders only for chosen kinds`() {
        val reminders = Plan.reminders(items, mapOf(PlanKind.CLASS to 15, PlanKind.SHIFT to 60), now)
        assertEquals(listOf(now.plusMinutes(45), now.plusHours(23)), reminders.map { it.at })
        assertEquals(1, Plan.reminders(items, mapOf(PlanKind.CLASS to 15, PlanKind.SHIFT to 60), now.plusMinutes(45)).size)
    }

    @Test fun `keeps settings`() {
        val settings = Settings("nl", mapOf(PlanKind.CLASS to 30), hidden = setOf(HomeSection.ALMA), favouriteDishes = setOf("a \"b\""))
            .move(HomeSection.TODAY, -1)
        assertEquals(settings, Settings.read(settings.write()))
        assertEquals(Settings(toured = false), Settings.read(null))
    }

    @Test fun `draws the widget`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val view = PlanSync.widget(context, items, now, true, Bundle()).apply(context, FrameLayout(context))
        assertEquals("Example class", view.findViewById<TextView>(R.id.title).text)
        assertEquals("Today", view.findViewById<TextView>(R.id.day).text)
        val empty = PlanSync.widget(context, emptyList(), now, false, Bundle()).apply(context, FrameLayout(context))
        assertNull(empty.findViewById<View>(R.id.title))
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun `draws the deadlines widget`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        fun due(title: String, at: LocalDateTime) = CalendarEntry(title, at, at, "Course", CalendarSource.TOLEDO)
        val far = now.plusDays(60)
        val info = InfoWidget.deadlines(listOf(due("Far", far), due("Over", now.minusHours(1)), due("Soon", now.plusDays(1))), now)
        // Also what is due after the two weeks of the agenda widget.
        assertEquals(listOf("Soon", "Far"), info.rows.map { it.title })
        assertEquals("Tomorrow ${now.clock()} · Course", info.rows.first().detail)
        val view = InfoWidget.DEADLINES.draw(context, info, false, Bundle()).apply(context, FrameLayout(context))
        assertEquals("Deadlines", view.findViewById<TextView>(R.id.day).text)
        assertEquals("Soon", view.findViewById<TextView>(R.id.title).text)
        val empty = InfoWidget.DEADLINES.draw(context, InfoWidget.deadlines(emptyList(), now), true, Bundle()).apply(context, FrameLayout(context))
        assertNull(empty.findViewById<View>(R.id.title))
        val big = Bundle().apply { putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 240) }
        for (dark in listOf(false, true)) {
            val shown = InfoWidget.DEADLINES.draw(context, InfoWidget.deadlines(List(4) { due("Example report ${it + 1}", now.plusDays(1L + 9 * it)) }, now), dark, big).apply(context, FrameLayout(context))
            shown.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY))
            shown.layout(0, 0, 640, 480)
            val image = android.graphics.Bitmap.createBitmap(640, 480, android.graphics.Bitmap.Config.ARGB_8888)
            shown.draw(android.graphics.Canvas(image))
            java.io.File("build/screens").mkdirs()
            java.io.File("build/screens/widget-deadlines-$dark.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun `draws the information widgets`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val info = WidgetInfo("Groep T, Today", listOf(WidgetInfo.Row("Example soup", "Soup · €1.00"), WidgetInfo.Row("Example dish", null)), StartPage.ALMA, now)
        assertEquals(info, WidgetInfo.read(info.write()))
        for (kind in InfoWidget.entries) for (shown in listOf(info, info.copy(rows = emptyList()), null)) {
            kind.draw(context, shown, true, Bundle()).apply(context, FrameLayout(context))
        }
        val view = InfoWidget.ALMA.draw(context, info, false, Bundle()).apply(context, FrameLayout(context))
        assertEquals("Groep T, Today", view.findViewById<TextView>(R.id.day).text)
        assertEquals("Soup · €1.00", view.findViewById<TextView>(R.id.place).text)
        InfoWidget.shortcuts(context, false).apply(context, FrameLayout(context))
        InfoWidget.drawAll(context)
    }

    @Test fun `loads the real information for the widgets`() = kotlinx.coroutines.runBlocking {
        org.junit.Assume.assumeTrue(System.getenv("LIVE_SITE") != null)
        val context = ApplicationProvider.getApplicationContext<Application>()
        // Pictures need a running app, and KU Leuven's library site refuses connections from the test machine.
        for (kind in listOf(InfoWidget.ALMA, InfoWidget.RECUP)) println("LIVE $kind ${kind.load(context, Store(context), LocalDateTime.now())}")
    }

    @Test fun `sets an alarm and shows the reminder once`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val store = Store(context)
        val start = LocalDateTime.now().plusMinutes(5)
        store.personal = listOf(PersonalItem(1, "Training", start, start.plusHours(1)), PersonalItem(2, "Later", start.plusHours(3), start.plusHours(4)))
        store.settings = Settings(reminders = mapOf(PlanKind.PERSONAL to 10))
        store.remindedUntil = LocalDateTime.now().minusMinutes(30)
        PlanSync.update(context)
        PlanSync.update(context)
        val shown = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
        assertEquals(1, shown.size)
        assertEquals("Training", shown.single().extras.getString("android.title"))
        assertNotNull(shadowOf(context.getSystemService(AlarmManager::class.java)).nextScheduledAlarm)
    }
}
