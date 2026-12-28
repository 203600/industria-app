package be.industriaapp.data

import be.industriaapp.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLDecoder
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * KU Leuven's temporary archive with the files of all courses, for as long as Blackboard is offline. It's a site
 * without an API, so this reads its pages, with the login that the student did there. [cookies] gives the login
 * cookies. Archive.swift reads the pages the same way.
 */
class Archive(private val cookies: (String) -> String?, private val kept: Kept, private val base: String = SITE) {
    /** When a page couldn't be read, while there was a kept one. */
    private val failed = ConcurrentHashMap<String, Instant>()

    suspend fun courses(): List<Course> = courses(page("$base/"))

    suspend fun contents(courseId: String, folder: String?): List<ContentItem> = contents(coursePage(courseId), folder)

    suspend fun attachments(courseId: String, contentId: String): List<Attachment> = attachments(coursePage(courseId), contentId)

    private suspend fun coursePage(courseId: String) = page(url(courseId, base))

    /**
     * The site has a hard time, so a page is only read again after an hour. When that fails, the kept one does for
     * ten minutes, because every item in a course asks for the same page.
     */
    private suspend fun page(url: String): Document = withContext(Dispatchers.IO) {
        fun within(time: Instant?, limit: Duration) = time != null && Duration.between(time, Instant.now()) < limit
        val recent = within(kept.date(url), Duration.ofHours(1)) || within(failed[url], Duration.ofMinutes(10))
        val html = kept.text(url).takeIf { recent } ?: try {
            load(url).also { kept.keep(url, it) }
        } catch (e: IOException) {
            // After logging in, the page has to be read again.
            if (e !is NotSignedIn) failed[url] = Instant.now()
            kept.text(url) ?: throw e
        }
        Jsoup.parse(html, url)
    }

    private fun load(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 30_000
        connection.readTimeout = 90_000
        connection.instanceFollowRedirects = false
        cookies(url)?.let { connection.setRequestProperty("Cookie", it) }
        try {
            when (val code = connection.responseCode) {
                200 -> Unit
                // On to the login.
                in 300..399, 401, 403 -> throw NotSignedIn()
                429, in 500..599 -> throw SiteBusy()
                else -> throw IOException("The archive answered $code")
            }
            val html = connection.inputStream.bufferedReader().use { it.readText() }
            val page = Jsoup.parse(html)
            if (page.selectFirst(".portal-course-list") == null) throw NotSignedIn()
            // It's still collecting the files of this course.
            if (url != "$base/" && materials(page) == null && recordingTree(page) == null) throw SiteBusy()
            return html
        } catch (_: SocketTimeoutException) {
            throw SiteBusy()
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val SITE = "https://lms-backup.icts.kuleuven.be"
        /** Sends the student to KU Leuven's login page if needed, and back here afterwards. */
        const val LOGIN = "$SITE/"
        /** Gives 200 when the page in the app shows the student's courses. */
        const val SIGNED_IN_SCRIPT = "(function(){return document.querySelector('.portal-course-list')?200:0})()"
        const val RECORDINGS_SITE = "https://cdnapisec.kaltura.com/"
        private const val PLAYER = "${RECORDINGS_SITE}p/2375821/embedPlaykitJs/uiconf_id/50977782?iframeembed=true&entry_id="
        private const val ID = "archive "
        private const val RECORDINGS = "recordings"

        /** The courses in the archive have other numbers than in Toledo itself, so that both can be in the app. */
        fun has(courseId: String) = courseId.startsWith(ID)

        fun url(courseId: String, base: String = SITE) = "$base/courses/${courseId.removePrefix(ID)}"

        fun isFile(url: String) = url.startsWith("$SITE/courses/") && "/files/" in url

        fun courses(page: Document): List<Course> = page.select(".portal-course").mapNotNull { row ->
            val code = row.selectFirst(".portal-course-id")?.text() ?: return@mapNotNull null
            // Communities have a K where courses have a B.
            Course(ID + code, row.selectFirst(".portal-course-name a")?.text() ?: return@mapNotNull null, code, community = code.split('-').contains("K"), lastOpened = null)
        }.sortedBy { it.community }

        private fun Element.sections() = select("> details.portal-section, > li > details.portal-section")
        /** The folder or item at the place [id], starting from the top of the course. */
        private fun Element.inside(id: String): Element? = id.split('.').fold(this as Element?) { section, i ->
            section?.let { if (it === this) it else it.selectFirst("> ul.portal-tree") }?.sections()?.getOrNull(i.toInt())
        }
        private fun Element.files() = select("> ul.portal-file-list > li.portal-file")
        private fun Element.title() = selectFirst("> summary")?.children()?.firstOrNull { it.tagName().matches(Regex("h\\d")) }?.text() ?: "Untitled"

        /** A course with both files and lesson recordings has a tab for each. Other courses have no tabs. */
        private fun withoutTabs(page: Document) = page.selectFirst("section.portal-panel > .portal-tree")
        private fun Element.hasRecordings() = selectFirst(".portal-kaltura-item") != null
        private fun materials(page: Document) = page.selectFirst("#panel-course-materials > .portal-tree") ?: withoutTabs(page)?.takeIf { !it.hasRecordings() }
        private fun recordingTree(page: Document) = page.selectFirst("#panel-kaltura") ?: withoutTabs(page)?.takeIf { it.hasRecordings() }

        /** The id of an item is its place, such as "0.2" for the third item in the first folder. */
        fun contents(page: Document, folder: String?): List<ContentItem> {
            if (folder == RECORDINGS) return recordings(page)
            val root = materials(page)
            val place = if (folder == null) root else root?.inside(folder)
            val sections = (if (folder == null) root?.sections() else place?.select("> ul.portal-tree")?.first()?.sections()).orEmpty()
            val items = sections.mapIndexed { i, section ->
                val hasMore = section.selectFirst("> ul.portal-tree > li") != null
                ContentItem(listOfNotNull(folder, i).joinToString("."), section.title(), "", if (hasMore) ContentKind.FOLDER else ContentKind.DOCUMENT, null)
            }
            // A folder with files of its own next to other folders.
            val own = if (folder != null && place?.files()?.isNotEmpty() == true) listOf(ContentItem(folder, place.title(), "", ContentKind.FILE, null)) else emptyList()
            val videos = if (folder == null && recordings(page).isNotEmpty()) listOf(ContentItem(RECORDINGS, t("Lesson recordings", "Lesopnames", "Enregistrements des cours"), "", ContentKind.FOLDER, null)) else emptyList()
            return own + items + videos
        }

        fun attachments(page: Document, contentId: String): List<Attachment> =
            materials(page)?.inside(contentId)?.files().orEmpty().mapNotNull { file ->
                val link = file.selectFirst("a[href*=/files/]:not([href$=/view])") ?: return@mapNotNull null
                Attachment(link.absUrl("href"), file.selectFirst("> span")?.ownText()?.trim()?.ifEmpty { null } ?: "File", null)
            }

        /** The links to recordings go to a site that doesn't exist. The archive itself shows this player instead. */
        private fun player(link: Element): String {
            val id = link.attr("data-kaltura-entry-id").ifEmpty { link.attr("href").substringAfter("/media/t/", "") }
            return if (id.matches(Regex("\\w+"))) player(id) else link.attr("href")
        }

        fun player(recording: String) = PLAYER + recording

        /** The id of the lesson recording that [url] shows. */
        fun recording(url: String): String? = url.takeIf { it.startsWith(PLAYER) }?.removePrefix(PLAYER)

        /**
         * Where a recording plays from. The first adapts to the connection and can have subtitles, the others are one file.
         * KU Leuven's login cookies aren't for this site.
         */
        fun streams(recording: String): List<VideoStream> {
            val address = "https://cdnapisec.kaltura.com/p/2375821/sp/237582100/playManifest/entryId/$recording/format"
            return listOf("applehttp/protocol/https/a.m3u8", "url/protocol/https/flavorParamIds/487081/a.mp4", "url/protocol/https/a.mp4").map { VideoStream("$address/$it", null) }
        }

        /** The versions of a recording to share: the sharp one, and one that is easier to send. */
        fun files(recording: String, name: String): List<VideoFile> = streams(recording).filter { it.url.endsWith(".mp4") }.map { VideoFile(it.url, "$name.mp4", 0) }

        private fun recordings(page: Document) = recordingTree(page)?.select(".portal-section").orEmpty().flatMap { section ->
            section.select("a[href^=https://]").map { link ->
                val name = runCatching { URLDecoder.decode(link.text(), "UTF-8") }.getOrDefault(link.text())
                val url = player(link)
                ContentItem(url, name, "<p>${org.jsoup.nodes.Entities.escape(section.title())}</p>", ContentKind.LINK, url)
            }
        }
    }
}
