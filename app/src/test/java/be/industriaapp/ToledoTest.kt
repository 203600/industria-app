package be.industriaapp

import be.industriaapp.data.Alma
import be.industriaapp.data.ContentKind
import be.industriaapp.data.Course
import be.industriaapp.data.KuLoket
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.Toledo
import be.industriaapp.data.ToledoRefused
import be.industriaapp.data.ToledoUpdate
import be.industriaapp.data.UpdateKind
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.jsoup.Jsoup
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Answers follow Blackboard's published REST API description. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ToledoTest {
    private val server = MockWebServer()
    private val answers = mutableMapOf<String, MockResponse>()
    private lateinit var toledo: Toledo
    private val course = Course("_1_1", "Dynamics", "B-KUL-T1", false, null)
    private val api = "/learn/api/public"

    @Before fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.getHeader("Cookie") != "session=1") MockResponse().setResponseCode(401)
                else answers[request.path!!.substringBefore("&since")] ?: MockResponse().setResponseCode(404)
        }
        server.start()
        server.url("").toString().trimEnd('/').let { toledo = Toledo({ "session=1" }, it, it) }
    }

    @After fun stop() = server.shutdown()

    private fun answer(path: String, json: String) {
        answers[path] = MockResponse().setBody(json)
    }

    @Test fun `reads this year's courses and the updates from the start page`() = runBlocking {
        answer(
            "/portal/api/enrollments",
            """[{"title":"Dynamics","learningUnitId":"U1","academicYear":2627,"available":true,"favorite":false,"type":"bcourse"},
              {"title":"Students","learningUnitId":"U2","academicYear":0,"available":true,"favorite":true,"type":"community"},
              {"title":"Statics","learningUnitId":"U3","academicYear":2526,"available":true,"type":"bcourse"},
              {"title":"Closed","learningUnitId":"U4","academicYear":2627,"available":false,"type":"bcourse"}]""",
        )
        answer(
            "/portal/api/events",
            """[{"id":1,"title":"Old","source":"Dynamics","date":1700000000000,"dismissed":false},
              {"id":2,"title":"New slides","source":"Dynamics","sourceId":"U1","subType":"gradebook","read":true,"date":1800000000000,"dismissed":false},
              {"id":3,"title":"Gone","source":"Dynamics","date":1800000000001,"dismissed":true}]""",
        )
        assertEquals(null, toledo.portal().unreadMail)
        answer("/portal/api/emails/unread", """{"origin":"x","value":7}""")
        val portal = toledo.portal()
        assertEquals(7, portal.unreadMail)
        assertEquals(listOf("Students" to true, "Dynamics" to false), portal.courses.map { it.name to it.community })
        assertEquals(listOf("New slides", "Old"), portal.updates.map { it.title })
        assertEquals(ToledoUpdate("2", "New slides", "Dynamics", "U1", UpdateKind.GRADE, Instant.ofEpochMilli(1800000000000), true), portal.updates[0])
    }

    @Test fun `a login page instead of the start page's data means not logged in`() {
        answer("/portal/api/enrollments", "<!DOCTYPE html><html></html>")
        assertThrows(NotSignedIn::class.java) { runBlocking { toledo.portal() } }
    }

    @Test fun `lists open courses from every page, last opened first`() = runBlocking {
        answer(
            "$api/v1/users/_9_1/courses?expand=course&limit=100",
            """{"results":[
              {"courseId":"_1_1","lastAccessed":"2026-12-01T10:00:00.000Z","availability":{"available":"Yes"},
               "course":{"id":"_1_1","courseId":"T1","name":"Dynamics","organization":false,"availability":{"available":"Yes"}}},
              {"courseId":"_2_1","course":{"id":"_2_1","courseId":"T2","name":"Closed","availability":{"available":"No"}}}],
              "paging":{"nextPage":"/learn/api/public/v1/users/_9_1/courses?offset=100"}}""",
        )
        answer(
            "$api/v1/users/_9_1/courses?offset=100",
            """{"results":[{"courseId":"_3_1","lastAccessed":"2026-12-20T10:00:00.000Z",
              "course":{"id":"_3_1","courseId":"T3","name":"Students","organization":true}}]}""",
        )
        val courses = toledo.courses("_9_1")
        assertEquals(listOf("Students", "Dynamics"), courses.map { it.name })
        assertEquals(listOf(true, false), courses.map { it.community })
    }

    @Test fun `a page that can't have attachments has none`() = runBlocking {
        val path = "$api/v1/courses/_1_1/contents/_2_1/attachments"
        answers[path] = MockResponse().setResponseCode(400)
        assertEquals(emptyList<Any>(), toledo.attachments("_1_1", "_2_1"))
        answers[path] = MockResponse().setResponseCode(500)
        assertEquals(500, (runCatching { toledo.attachments("_1_1", "_2_1") }.exceptionOrNull() as? be.industriaapp.data.ToledoRefused)?.code)
    }

    @Test fun `tells folders, files, links and tasks apart`() = runBlocking {
        fun item(id: Int, handler: String, extra: String = "") =
            """{"id":"_${id}_1","title":"Item $id","contentHandler":{"id":"resource/$handler"$extra},"availability":{"available":"Yes"}}"""
        answer(
            "$api/v1/courses/_1_1/contents?limit=100",
            """{"results":[${item(1, "x-bb-folder")},${item(2, "x-bb-file")},
              ${item(3, "x-bb-externallink", ""","url":"https://example.org"""")},${item(4, "x-bb-asmt-test-link")},
              ${item(5, "x-bb-document")},${item(6, "x-bb-blti-link")}]}""",
        )
        val items = toledo.contents("_1_1")
        assertEquals(
            listOf(ContentKind.FOLDER, ContentKind.FILE, ContentKind.LINK, ContentKind.TASK, ContentKind.DOCUMENT, ContentKind.OTHER),
            items.map { it.kind },
        )
        assertEquals("https://example.org", items[2].url)
    }

    @Test fun `finds lesson recordings`() = runBlocking {
        answer(
            "$api/v1/courses/_1_1/contents?limit=100",
            """{"results":[
              {"id":"_1_1","title":"Kaltura Media Gallery","contentHandler":{"id":"resource/x-bb-bltiplacement-KalturaMediaGalleryCourseContent"}},
              {"id":"_2_1","title":"Media Gallery","contentHandler":{"id":"resource/x-bb-blti-link","url":"https://example.org/hosted/index/course-gallery"}},
              {"id":"_3_1","title":"Example lesson","contentHandler":{"id":"resource/x-bb-blti-link","url":"https://kaltura-kaf.edu.kuleuven.cloud/browseandembed/index/media/entryid/1_example0/showDescription/false"}},
              {"id":"_4_1","title":"Media Gallery rules","contentHandler":{"id":"resource/x-bb-document"}}]}""",
        )
        val items = toledo.contents("_1_1")
        assertEquals(listOf(ContentKind.RECORDINGS, ContentKind.RECORDINGS, ContentKind.LINK, ContentKind.DOCUMENT), items.map { it.kind })
        assertEquals(listOf("Lesson recordings", "Media Gallery", "Example lesson", "Media Gallery rules"), items.map { it.title })
        assertEquals("1_example0", be.industriaapp.data.Archive.recording(items[2].url!!))

        val found = """{"items":[{"id":"1_example0","title":"Lesson 1","length":"01:25:30"},{"id":"0_example1","title":"","length":""}],"more":true}"""
        val recordings = be.industriaapp.data.Gallery.recordings(found)!!
        assertEquals(listOf("Lesson 1" to "1:25:30", "Lesson recording" to null), recordings.map { it.title to it.length })
        assertEquals(listOf("1_example0", "0_example1"), recordings.map { be.industriaapp.data.Archive.recording(it.url!!) })
        assertEquals(true, be.industriaapp.data.Gallery.hasMore(found))
        assertEquals(null, be.industriaapp.data.Gallery.recordings("null"))
    }

    @Test fun `matches grades to their columns`() = runBlocking {
        answer(
            "$api/v2/courses/_1_1/gradebook/columns?limit=100",
            """{"results":[{"id":"_5_1","name":"Lab","score":{"possible":20},"grading":{"due":"2026-12-10T22:59:00.000Z"}},
              {"id":"_6_1","name":"Exam","score":{"possible":20}},{"id":"_7_1","name":"Attendance","score":{"possible":0}}]}""",
        )
        answer(
            "$api/v2/courses/_1_1/gradebook/users/_9_1?limit=100",
            """{"results":[{"columnId":"_5_1","displayGrade":{"scaleType":"Score","score":14.5}},
              {"columnId":"_7_1","text":"Pass"}]}""",
        )
        assertEquals(listOf("14.5 / 20", null, "Pass"), toledo.grades("_1_1", "_9_1").map { it.score })
    }

    @Test fun `shows deadlines at the time they are due`() = runBlocking {
        answer(
            "$api/v1/calendars/items?since=2027-02-01T00:00:00Z&until=2027-05-17T00:00:00Z&limit=200",
            """{"results":[{"id":"1","type":"GradebookColumn","title":"Report","calendarName":"Dynamics",
              "start":"2027-02-16T10:00:00.000Z","end":"2027-02-16T22:59:00.000Z"}]}""",
        )
        val entry = toledo.calendar(Instant.parse("2027-02-01T00:00:00Z"), ZoneId.of("Europe/Brussels")).single()
        assertEquals(LocalDateTime.of(2027, 2, 16, 23, 59), entry.start)
        assertEquals("Dynamics", entry.location)
    }

    private val viewer = "locale=en_GB&isInlineRender=true&xythos-download=true&render=inline"

    /** The viewer of Toledo for the file at [path]. It still has to make the PDF the first time. */
    private fun viewer(path: String) {
        answers["$path?$viewer"] = MockResponse().setResponseCode(302).setHeader("Location", "/ui/1/index.html?hash=h1&tenantId=t1&status=converting&originalUrl=https%3A%2F%2Fx.example%2F1%3Fa%3Db")
        answer("/ui/1/index.html?hash=h1&tenantId=t1&status=converting&originalUrl=https%3A%2F%2Fx.example%2F1%3Fa%3Db", "<html></html>")
        answer("/api/v1/tenants/t1/documents/h1?url=https%3A%2F%2Fx.example%2F1%3Fa%3Db", """{"status":"converting","urls":{"poll":"/poll/1"}}""")
        answer("/poll/1", """{"status":"done","requiredConversion":true,"urls":{"original":"x","pdf":"${server.url("/files/converted.pdf")}"}}""")
        answer("/files/converted.pdf", "%PDF slides")
    }

    @Test fun `opens a presentation as the PDF of Toledo's viewer`() = runBlocking {
        val folder = File.createTempFile("slides", "").apply { delete() }
        answer("$api/v1/courses/_1_1/contents/_5_1/attachments/_7_1/download", "pptx")
        answer("/learn/api/v1/courses/_1_1/contents/_5_1", """{"contentDetail":{"resource/x-bb-file":{"file":{"permanentUrl":"/bbcswebdav/pid-5/xid-7"}}}}""")
        viewer("/bbcswebdav/pid-5/xid-7")
        val file = toledo.download(toledo.attachmentUrl("_1_1", "_5_1", "_7_1"), folder, "Week 1.2 forces.pptx")
        assertEquals("Week 1.2 forces.pdf", file.name)
        assertEquals("%PDF slides", file.readText())
        assertEquals(listOf(file), folder.listFiles()!!.toList())

        // A link in a text, where only the site knows the name.
        answers["/bbcswebdav/pid-6/xid-8?key=1"] = MockResponse().setBody("ppt").setHeader("Content-Disposition", "attachment; filename=\"Old.PPT\"")
        viewer("/bbcswebdav/pid-6/xid-8")
        assertEquals("Old.pdf", toledo.download(server.url("/bbcswebdav/pid-6/xid-8?key=1").toString(), folder).name)
        folder.deleteRecursively()
        Unit
    }

    @Test fun `keeps a presentation as it is without a PDF`() = runBlocking {
        val folder = File.createTempFile("slides", "").apply { delete() }
        val url = toledo.attachmentUrl("_1_1", "_5_1", "_7_1")
        answer(url.substringAfter(server.url("").toString().trimEnd('/')), "pptx")
        assertEquals("pptx", toledo.download(url, folder, "a.pptx").readText())

        answer("/learn/api/v1/courses/_1_1/contents/_5_1", """{"contentDetail":{"resource/x-bb-file":{"file":{"permanentUrl":"/bbcswebdav/pid-5/xid-7"}}}}""")
        viewer("/bbcswebdav/pid-5/xid-7")
        answer("/poll/1", """{"status":"failed","failureReason":"Password"}""")
        assertEquals("a.pptx", toledo.download(url, folder, "a.pptx").name)
        answer("/poll/1", """{"status":"done","urls":{"pdf":"${server.url("/gone")}"}}""")
        assertEquals("a.pptx", toledo.download(url, folder, "a.pptx").name)
        folder.deleteRecursively()
        Unit
    }

    @Test fun `reads announcements and downloads through a redirect`() = runBlocking {
        answer("$api/v1/courses/_1_1/announcements?limit=50", """{"results":[{"id":"1","title":"Hi","body":"<p>Text</p>","created":"2026-12-01T10:00:00.000Z"}]}""")
        assertEquals("<p>Text</p>", toledo.announcements(course).single().html)
        val url = toledo.attachmentUrl("_1_1", "_2_1", "_3_1")
        answers[url.removePrefix(server.url("").toString().trimEnd('/'))] = MockResponse().setResponseCode(302).setHeader("Location", "/file")
        answer("/file", "content")
        val folder = File(System.getProperty("java.io.tmpdir"), "toledo-test")
        var bytes = 0L
        val file = toledo.download(url, folder, "../week 1.pdf") { bytes = it }
        assertEquals("content", file.readText())
        assertEquals(folder, file.parentFile)
        assertEquals(7, bytes)
        assertEquals(7, toledo.size(url))
        assertEquals(emptyList<String>(), folder.list()!!.filter { it.endsWith(".part") })
    }

    @Test fun `says when the login has ended`() {
        val expired = Toledo({ null }, server.url("").toString().trimEnd('/'))
        assertThrows(NotSignedIn::class.java) { runBlocking { expired.userId() } }
    }

    @Test fun `real sites answer as expected`() = runBlocking {
        assumeTrue(System.getenv("LIVE_SITE") == "1")
        // Toledo is down now and then.
        val refused = runCatching { Toledo({ null }).userId() }.exceptionOrNull()
        assertTrue("$refused", refused is NotSignedIn || (refused as? ToledoRefused)?.down == true)
        val (day, menu) = Alma.nextMenu("groep-t", LocalDate.now())!!
        println("ALMA from $day")
        menu.take(6).forEach { println("ALMA $it") }
        println("ALMA total ${menu.size} in ${menu.map { it.category }.distinct()}")
    }

    @Test fun `finds the timetable link in KU Loket's answer`() {
        assertEquals(
            "https://cloud.timeedit.net/s.ics?x=1",
            KuLoket.link("""{"d":{"results":[{"Studentid":"1","Schedulelink":"https://cloud.timeedit.net/s.ics?x=1"}]}}"""),
        )
        assertEquals("", KuLoket.link("""{"d":{"results":[{"Studentid":"1","Schedulelink":""}]}}"""))
        assertEquals(null, KuLoket.link("Login to KU Loket"))
        assertEquals(true, KuLoket.isFeed(KuLoket.FEED))
        assertEquals(false, KuLoket.isFeed("https://idp.kuleuven.be/idp/profile/SAML2/POST/SSO"))
    }

    @Test fun `reads the days that Alma opens`() = assertEquals(
        listOf(LocalDate.of(2026, 12, 25), LocalDate.of(2027, 1, 4)),
        Alma.dates(Jsoup.parse("""<div data-dates="[&quot;2026-12-25&quot;,&quot;2027-01-04&quot;]"></div>""")),
    )

    @Test fun `reads an Alma menu`() {
        val dish = Alma.parse(
            Jsoup.parse(
                """<div class="text-custom-title" id="1">Warm buffet (6)</div><div class="js-menu" id="2">
                <picture><source srcset="/files/a.webp 375w"></picture><h4>Lasagne</h4>
                <div class="js-price" data-type="kul"><span>€6<span> <span>.15</span></span></span></div>
                <div class="absolute"><img alt="Vegan" src="/files/vegan-label-EN-NL.png"><img alt="Laag" src="/files/B-Laag.png"></div></div>""",
            ),
        ).single()
        assertEquals("Warm buffet", dish.category)
        assertEquals(listOf("€6.15"), dish.prices)
        assertEquals(listOf("Vegan"), dish.labels)
        assertEquals("https://www.alma.be/files/a.webp", dish.imageUrl)
    }
}
