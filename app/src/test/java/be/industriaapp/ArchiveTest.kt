package be.industriaapp

import be.industriaapp.data.Archive
import be.industriaapp.data.ContentKind
import be.industriaapp.data.Kept
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.SiteBusy
import be.industriaapp.data.Toledo
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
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
        kept = Kept(folder.newFolder("kept"))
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
        assertEquals("https://kaltura.kuleuven.be/media/t/1_example", recording.url)
        assertTrue("Lectures / Week 1" in recording.html)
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

    @Test fun `removes the files that weren't opened for the longest time`() {
        val small = Kept(folder.newFolder("small"), limit = 1000)
        val files = (1..5).map { i ->
            val file = File(folder.newFolder("f$i"), "$i.pdf").apply { writeText("x".repeat(240)) }
            small.keep("https://example.org/$i", file).also { it.parentFile!!.setLastModified(1000L * i) }
        }
        assertFalse(files[0].exists())
        assertTrue(files.drop(1).all { it.exists() })
    }
}
