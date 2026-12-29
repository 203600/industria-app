package be.industriaapp

import be.industriaapp.data.Archive
import be.industriaapp.data.ContentKind
import be.industriaapp.data.IsVideo
import be.industriaapp.data.Kept
import be.industriaapp.data.NoRoom
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.SiteBusy
import be.industriaapp.data.OldCourses
import be.industriaapp.data.NotKept
import be.industriaapp.data.Course
import be.industriaapp.data.Toledo
import be.industriaapp.data.VideoStream
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.jsoup.Jsoup
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.time.Instant

/** The pages in resources/ have the structure of KU Leuven's archive, with made-up content. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ArchiveTest {
    @get:Rule val folder = TemporaryFolder()
    private val server = MockWebServer()
    private lateinit var kept: Kept
    private val base get() = server.url("").toString().trimEnd('/')
    private fun resource(name: String) = javaClass.getResource("/$name.html")!!.readText()

    @Before fun start() {
        server.start()
        kept = Kept(folder.newFolder("kept"), spare = 0) { 10_000_000_000 }
    }

    @After fun stop() = server.shutdown()

    @Test fun `reads the courses, with communities last`() {
        val courses = Archive.courses(Jsoup.parse(resource("archive-courses")))
        assertEquals(listOf("Example & course A", "Example community"), courses.map { it.name })
        assertEquals("ULTRA-C100-B-2627", courses[0].code)
        assertTrue(courses.all { Archive.has(it.id) })
        assertEquals("${Archive.SITE}/courses/ULTRA-C100-B-2627", Archive.url(courses[0].id))
    }

    @Test fun `reads folders, files and recordings`() {
        val page = Jsoup.parse(resource("archive-course"), Archive.SITE)
        val top = Archive.contents(page, null)
        assertEquals(listOf("Slides" to ContentKind.FOLDER, "Practical information" to ContentKind.DOCUMENT), top.dropLast(1).map { it.title to it.kind })
        val slides = Archive.contents(page, top[0].id)
        assertEquals(listOf("Slides" to ContentKind.FILE, "Week 1" to ContentKind.DOCUMENT, "Week 2" to ContentKind.FOLDER), slides.map { it.title to it.kind })
        assertEquals("overview.pdf", Archive.attachments(page, slides[0].id).single().name)
        val file = Archive.attachments(page, slides[1].id).single()
        assertEquals("week 1.pdf", file.name)
        assertEquals("${Archive.SITE}/courses/ULTRA-C100-B-2627/files/xid-2_1", file.id)
        assertTrue(Archive.isFile(file.id))
        val exercises = Archive.contents(page, slides[2].id).single()
        assertEquals("film.MOV", Archive.attachments(page, exercises.id).single().name)
        assertEquals(emptyList<Any>(), Archive.attachments(page, top[1].id))
        val recording = Archive.contents(page, top.last().id).single()
        assertEquals("First lecture (07:49)", recording.title)
        assertEquals("https://cdnapisec.kaltura.com/p/2375821/embedPlaykitJs/uiconf_id/50977782?iframeembed=true&entry_id=1_example", recording.url)
        // It plays in the app's own player.
        assertEquals("1_example", Archive.recording(recording.url!!))
        assertNull(Archive.recording("https://www.example.com/1_example"))
        assertEquals("https://cdnapisec.kaltura.com/p/2375821/sp/237582100/playManifest/entryId/1_example/format/url/protocol/https/a.mp4", Archive.streams("1_example").last().url)
        assertTrue(Archive.streams("1_example").all { it.cookie == null })
        assertTrue("Lectures / Week 1" in recording.html)
    }

    @Test fun `opens a course without tabs`() = runBlocking {
        val tabs = resource("archive-course")
        /** The page with only what is in the tab [id]. */
        fun only(id: String) = """<div class="portal-course-list"></div><section class="portal-panel"><div class="portal-viewer-toolbar"></div>${Jsoup.parse(tabs).selectFirst("#$id > .portal-tree")!!.outerHtml()}</section>"""
        val archive = Archive({ "session=1" }, kept, base)
        server.enqueue(MockResponse().setBody(only("panel-course-materials")))
        val top = archive.contents("archive A", null)
        assertEquals(listOf("Slides", "Practical information"), top.map { it.title })
        assertEquals("overview.pdf", archive.attachments("archive A", top[0].id).single().name)
        server.enqueue(MockResponse().setBody(only("panel-kaltura")))
        assertEquals(1, archive.contents("archive B", null).size)
        assertEquals("First lecture (07:49)", archive.contents("archive B", "recordings").single().title)
    }

    @Test fun `asks the busy site once, and keeps the page`() = runBlocking {
        val archive = Archive({ "session=1" }, kept, base)
        server.enqueue(MockResponse().setBody(resource("archive-courses")))
        assertEquals(2, archive.courses().size)
        assertEquals(2, archive.courses().size)
        assertEquals(1, server.requestCount)
        // An old page is read again, and stays when the site is too busy.
        folder.root.walk().filter { it.isFile }.forEach { it.setLastModified(System.currentTimeMillis() - 2 * 3600_000) }
        server.enqueue(MockResponse().setResponseCode(503))
        assertEquals(2, archive.courses().size)
        assertEquals(2, server.requestCount)
        // Not again for each item in a course.
        assertEquals(2, archive.courses().size)
        assertEquals(2, server.requestCount)
    }

    @Test fun `sees that the student isn't logged in, or that a course isn't ready`() {
        val archive = Archive({ null }, kept, base)
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "https://idp.kuleuven.be/idp/"))
        assertThrows(NotSignedIn::class.java) { runBlocking { archive.courses() } }
        server.enqueue(MockResponse().setBody("<form>Log in</form>"))
        assertThrows(NotSignedIn::class.java) { runBlocking { archive.courses() } }
        server.enqueue(MockResponse().setBody(resource("archive-courses")))
        assertThrows(SiteBusy::class.java) { runBlocking { archive.contents("archive ULTRA-C100-B-2627", null) } }
        assertNull(kept.text("$base/courses/ULTRA-C100-B-2627"))
    }

    @Test fun `never saves a login page as a file`() {
        val toledo = Toledo({ "session=1" }, base, base, kept)
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "https://idp.kuleuven.be/idp/"))
        assertThrows(NotSignedIn::class.java) { runBlocking { toledo.download("$base/file", folder.newFolder("a"), "week 1.pdf") } }
    }

    @Test fun `keeps answers and files, but not videos`() = runBlocking {
        val online = Toledo({ "session=1" }, base, base, kept)
        val offline = Toledo({ null }, base, base, kept, offline = true)
        server.enqueue(MockResponse().setBody("""{"id":"_9_1"}"""))
        assertThrows(IOException::class.java) { runBlocking { offline.userId() } }
        assertEquals("_9_1", online.userId())
        assertEquals("_9_1", offline.userId())

        val downloads = folder.newFolder("downloads")
        server.enqueue(MockResponse().setBody("slides"))
        val file = online.download("$base/1", downloads, "week 1.pdf")
        assertEquals("week 1.pdf", file.name)
        assertEquals("slides", offline.download("$base/1", downloads).readText())
        assertEquals(0, downloads.listFiles()!!.size)
        // The newest version of the file takes its place, and the last one stays when it fails.
        server.enqueue(MockResponse().setBody("new slides"))
        online.download("$base/1", downloads, "week 1b.pdf")
        server.enqueue(MockResponse().setResponseCode(503))
        assertEquals("new slides", online.download("$base/1", downloads, "week 1b.pdf").readText())

        server.enqueue(MockResponse().setBody("film"))
        assertEquals(downloads, online.download("$base/2", downloads, "film.MOV").parentFile)
        assertThrows(IOException::class.java) { runBlocking { offline.download("$base/2", downloads) } }
        kept.clear()
        assertThrows(IOException::class.java) { runBlocking { offline.userId() } }
        Unit
    }

    @Test fun `plays a video without downloading it`() = runBlocking {
        val toledo = Toledo({ "session=1" }, base, base, kept)
        val downloads = folder.newFolder("downloads")
        server.enqueue(MockResponse().setHeader("Content-Type", "video/mp4").setHeader("Content-Disposition", "attachment; filename=\"lecture.bin\"").setBody("film"))
        assertEquals("lecture.mp4", assertThrows(IsVideo::class.java) { runBlocking { toledo.download("$base/1", downloads, videos = false) } }.name)
        assertEquals(0, downloads.listFiles()!!.size)
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/film.mp4"))
        server.enqueue(MockResponse().setBody("film"))
        assertEquals(VideoStream("$base/film.mp4", "session=1"), toledo.stream("$base/1"))
    }

    @Test fun `turns presentations that were saved before into PDFs, once`() = runBlocking {
        var downloads = 0
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path!!.substringBefore('?').removePrefix("/learn/api/public")
                return when {
                    path.endsWith("/contents") -> MockResponse().setBody("""{"results":[{"id":"d","title":"d","contentHandler":{"id":"resource/x-bb-file"}}]}""")
                    path.endsWith("/attachments") -> MockResponse().setBody("""{"results":[{"id":"1","fileName":"week 1.pptx"}]}""")
                    path.endsWith("/download") -> MockResponse().setBody("pptx").also { downloads++ }
                    else -> MockResponse().setResponseCode(403)
                }
            }
        }
        val toledo = Toledo({ "session=1" }, base, base, kept)
        val url = toledo.attachmentUrl("_1_1", "d", "1")
        kept.keep(url, File(folder.newFolder("before"), "week 1.pptx").apply { writeText("pptx") })
        suspend fun save() = ToledoSaver(toledo, Archive({ null }, kept, base), kept, folder.newFolder(), pause = 0).save(Course("_1_1", "A", "A", false, null), null)
        save()
        // Once to see that it's a presentation, and again because there is no PDF.
        assertEquals(2, downloads)
        assertEquals("week 1.pptx", kept.file(url)?.name)
        save()
        assertEquals(2, downloads)
    }

    @Test fun `saves a whole course, except its videos`() = runBlocking {
        val asked = mutableListOf<String>()
        val modified = "2026-01-01T10:00:00.000Z"
        var broken = false
        var large = false
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path!!.substringBefore('?').removePrefix("/learn/api/public")
                asked += path
                fun items(vararg all: String) = MockResponse().setBody("""{"results":[${all.joinToString(",")}]}""")
                fun item(id: String, kind: String, body: String = "") = """{"id":"$id","title":"$id","modified":"$modified","body":"$body","contentHandler":{"id":"resource/$kind"}}"""
                return when (path) {
                    "/v1/users/me" -> MockResponse().setBody("""{"id":"_9_1"}""")
                    "/v1/users/_9_1/courses" -> items("""{"course":{"id":"_1_1","name":"A","courseId":"A"}}""")
                    "/v1/courses/_1_1/contents" -> items(item("f", "x-bb-folder"), item("closed", "x-bb-folder"))
                    "/v1/courses/_1_1/contents/f/children" -> items(item("d", "x-bb-document", "<a href='https://example.org/x.pdf'>x</a>"))
                    "/v1/courses/_1_1/contents/d/attachments" -> items("""{"id":"1","fileName":"week 1.pdf"}""", """{"id":"2","fileName":"film.mp4"}""")
                    "/v1/courses/_1_1/contents/d/attachments/1/download" -> if (broken) MockResponse().setResponseCode(503) else MockResponse().setBody("file")
                    "/v1/courses/_1_1/contents/d/attachments/2/download" -> MockResponse().setBody("film").apply { if (large) setHeader("Content-Length", 60_000_000) }
                    "/v1/courses/_1_1/announcements" -> items()
                    else -> MockResponse().setResponseCode(403)
                }
            }
        }
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val toledo = Toledo({ "session=1" }, base, base, kept)
        suspend fun all(now: Instant) = ToledoSaver.saveAll(context, toledo, Archive({ null }, kept, base), kept, now = now, pause = 0)
        val now = Instant.now()
        broken = true
        assertThrows(IOException::class.java) { runBlocking { all(now) } }
        broken = false
        all(now)
        val offline = Toledo({ null }, base, base, kept, offline = true)
        assertEquals("week 1.pdf", offline.download(offline.attachmentUrl("_1_1", "d", "1"), folder.root).name)
        assertEquals("f", offline.contents("_1_1").first().title)
        assertFalse(asked.any { it.endsWith("/2/download") || "example" in it })
        // Next year the course is gone, but its files stay, also when the space is full.
        val lastYear = toledo.courses("_9_1").single()
        val other = lastYear.copy(id = "_2_1", name = "B")
        val old = OldCourses(kept)
        old.remember(listOf(lastYear))
        assertEquals(emptyList<Course>(), old.without(listOf(lastYear)))
        old.remember(listOf(other), before = listOf(lastYear))
        assertEquals(listOf(lastYear), old.without(listOf(other)))
        val everything = ToledoSaver.everything(lastYear, "_9_1", kept, base)
        val slides = toledo.attachmentUrl("_1_1", "d", "1")
        assertTrue(slides in everything)
        kept.hold(lastYear.id, everything)
        assertTrue(kept.holds(lastYear.id))
        val home = kept.file(slides)!!.parentFile!!.parentFile!!.parentFile!!
        val full = Kept(home, spare = 0) { 1 }
        val fresh = File(folder.newFolder("fresh"), "new.pdf").apply { writeText("n") }
        val recent = File(home, "files/recent").apply { mkdirs() }
        fresh.copyTo(File(recent, "new.pdf"))
        full.makeRoom()
        assertFalse(recent.exists())
        assertEquals("week 1.pdf", full.file(slides)?.name)
        // The course is back, and later the student deletes it.
        old.remember(listOf(lastYear, other))
        assertFalse(kept.holds(lastYear.id))
        assertEquals(emptyList<Course>(), old.without(listOf(lastYear, other)))
        val copy = Kept(folder.newFolder("copy"), spare = 0) { 1_000_000_000 }
        home.copyRecursively(File(folder.root, "copy"), overwrite = true)
        OldCourses(copy).forget(lastYear.id)
        ToledoSaver.everything(lastYear, "_9_1", copy, base).forEach(copy::remove)
        assertEquals(emptyList<Course>(), OldCourses(copy).without(listOf(other)))
        assertNull(copy.file(slides))
        assertThrows(NotKept::class.java) { runBlocking { Toledo({ null }, base, base, copy, offline = true).contents("_1_1") } }

        // Not again on the same day, and the next day only what changed.
        asked.clear()
        all(now.plusSeconds(3600))
        assertFalse(asked.any { "contents" in it })
        all(now.plusSeconds(25 * 3600))
        assertTrue(asked.any { "contents" in it })
        assertFalse(asked.any { it.endsWith("/download") })

        // The student wants the videos too.
        val withVideos = Kept(folder.newFolder("videos"), spare = 0, videos = { true }) { 1_000_000_000 }
        val site = Toledo({ "session=1" }, base, base, withVideos)
        ToledoSaver.saveAll(context, site, Archive({ null }, withVideos, base), withVideos, videos = true, now, pause = 0)
        val film = site.attachmentUrl("_1_1", "d", "2")
        assertEquals("film.mp4", withVideos.file(film)?.name)
        // The rest is the work of the other job.
        assertNull(withVideos.file(site.attachmentUrl("_1_1", "d", "1")))
        withVideos.removeVideos()
        assertNull(withVideos.file(film))
        // This one is too large, and doesn't stop the rest.
        val small = Kept(folder.newFolder("small"), spare = 0, videos = { true }) { 200_000_000 }
        val saver = ToledoSaver(Toledo({ "session=1" }, base, base, small), Archive({ null }, small, base), small, folder.newFolder("saving"), pause = 0)
        large = true
        val course = site.courses("_9_1").first()
        assertFalse(saver.save(course, null, videos = true))
        assertNull(small.file(film))
        assertTrue(saver.save(course, null))
    }

    @Test fun `saves a course from the archive and stops without room`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when {
                "/files/" in request.path!! -> MockResponse().setBody("file")
                else -> MockResponse().setBody(resource("archive-course").replace("href=\"/courses", "href=\"$base/courses"))
            }
        }
        val course = Archive.courses(Jsoup.parse(resource("archive-courses"))).first()
        var count = 0
        ToledoSaver(Toledo({ "session=1" }, base, base, kept), Archive({ "session=1" }, kept, base), kept, folder.newFolder("saving"), pause = 0) { count = it }.save(course, null)
        assertEquals(2, count)
        assertEquals("overview.pdf", kept.file("$base/courses/ULTRA-C100-B-2627/files/xid-1_1")?.name)
        val full = Kept(folder.newFolder("full"), spare = 0) { 1000 }
        assertThrows(NoRoom::class.java) {
            runBlocking { ToledoSaver(Toledo({ "session=1" }, base, base, full), Archive({ "session=1" }, full, base), full, folder.newFolder("saving2"), pause = 0).save(course, null) }
        }
        Unit
    }

    @Test fun `removes the files that weren't opened for the longest time`() {
        val small = Kept(folder.newFolder("small"), spare = 0) { 1000 }
        val files = (1..5).map { i ->
            val file = File(folder.newFolder("f$i"), "$i.pdf").apply { writeText("x".repeat(240)) }
            small.keep("https://example.org/$i", file).also { it.parentFile!!.setLastModified(1000L * i) }
        }
        assertFalse(files[0].exists())
        assertTrue(files.drop(1).all { it.exists() })
    }
}
