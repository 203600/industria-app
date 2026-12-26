package be.industriaapp

import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import be.industriaapp.data.CrewParser
import be.industriaapp.data.OpenShift
import be.industriaapp.data.Reward
import be.industriaapp.data.Shift
import be.industriaapp.data.Store
import be.industriaapp.data.Toledo
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDateTime

/** The pages have the structure of the real ones, with other shifts and rewards. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class CrewTest {
    @Test fun `reads places and points of shifts`() {
        fun card(places: String) = """<article class="shifts-mobile-card card mb-2"><div class="card-body"><div class="small text-muted mb-1">Example activity</div>
            <h2 class="h6 mb-1">Set up</h2><p class="small">Put 1/2 of the tables ready</p><p class="small mb-1">09/02/2027 10:00 – 11:00</p><p>$places</p><button>Details</button></div></article>"""
        val day = LocalDateTime.of(2027, 2, 9, 10, 0)
        val shift = OpenShift(Shift("Set up", day, day.plusHours(1), null), "Example activity", 76, "Put 1/2 of the tables ready", 0, 2, 1)
        fun read(vararg places: String) = CrewParser.shifts(Jsoup.parse("<main>${places.joinToString("") { card(it) }}</main>"), 76)
        assertEquals(listOf(shift, shift.copy(taken = 2, points = null)), read("0/2 · 1 pt", "2/2"))
        assertEquals(listOf(2, 0), read("0/2 · 1 pt", "2/2").map { it.free })
        assertEquals(emptyList<OpenShift>(), read(""))
    }

    @Test fun `reads rewards, cheapest first`() {
        fun card(title: String, points: String) = """<div class="card h-100 reward-card"><img class="reward-card__image" src="/x.png"><div class="card-body d-flex flex-column">
            <div class="reward-card__heading"><h2 class="h6 reward-card__title mb-0">$title</h2><span class="reward-card__points-badge">$points</span></div>
            <p class="small text-muted">About $title</p><a class="btn" href="mailto:x@example.org">Aanvragen</a></div></div>"""
        val page = Jsoup.parse("""<main><span class="page-points__value">11</span>${card("Shirt", "20")}${card("Token", "1")}${card("Broken", "")}</main>""")
        assertEquals(listOf(Reward("Token", "About Token", 1), Reward("Shirt", "About Shirt", 20)), CrewParser.rewards(page))
    }

    @Test fun `tells about new updates once, and asks to log in again once`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shown = shadowOf(app.getSystemService(NotificationManager::class.java))
        val store = Store(app)
        val now = Instant.parse("2027-02-09T08:00:00Z")
        var events = emptyList<Int>()
        var loggedIn = true
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when {
                !loggedIn -> MockResponse().setResponseCode(401)
                "events" in request.path!! -> MockResponse().setBody(events.joinToString(",", "[", "]") { """{"id":$it,"title":"Update $it","source":"Dynamics","date":${now.toEpochMilli() - 1000}}""" })
                else -> MockResponse().setBody("[]")
            }
        }
        server.start()
        val base = server.url("").toString().trimEnd('/')
        suspend fun check() = ToledoNews.check(app, Toledo({ null }, base, base), now)

        events = listOf(1)
        check()
        assertEquals("Off until the student turns it on", null, store.toledoKnown)
        store.settings = store.settings.copy(toledoNews = true)
        check()
        assertEquals("Nothing the first time", 0, shown.size())
        events = listOf(1, 2)
        check()
        check()
        assertEquals(listOf("Update 2"), shown.allNotifications.map { shadowOf(it).contentTitle.toString() })
        events = (1..8).toList()
        check()
        assertEquals(2, shown.size())
        loggedIn = false
        check()
        assertEquals(3, shown.size())
        app.getSystemService(NotificationManager::class.java).cancelAll()
        check()
        assertEquals(0, shown.size())
        server.shutdown()
    }
}
