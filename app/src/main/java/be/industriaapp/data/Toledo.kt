package be.industriaapp.data

import android.webkit.URLUtil
import be.industriaapp.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class Course(val id: String, val name: String, val code: String, val community: Boolean, val lastOpened: Instant?)

data class Announcement(val id: String, val course: String, val title: String, val html: String, val posted: Instant?)

enum class UpdateKind { ANNOUNCEMENT, CONTENT, DEADLINE, GRADE, TEST, MESSAGE, OTHER }

/** Something new in a course. [courseCode] is the same as [Course.code]. */
data class ToledoUpdate(
    val id: String, val title: String, val course: String, val courseCode: String?, val kind: UpdateKind, val posted: Instant?, val read: Boolean = false,
)

/** What KU Leuven's own start page for Toledo knows. [unreadMail] is null when it doesn't say. */
data class Portal(val courses: List<Course>, val updates: List<ToledoUpdate>, val unreadMail: Int? = null)

/** [RECORDINGS] is the list of lesson recordings, see [Gallery]. */
enum class ContentKind { FOLDER, DOCUMENT, FILE, LINK, TASK, RECORDINGS, OTHER }

/** [length] is how long a recording takes, such as "1:25:30". */
data class ContentItem(
    val id: String, val title: String, val html: String, val kind: ContentKind, val url: String?, val modified: Instant? = null, val length: String? = null,
)

data class Attachment(val id: String, val name: String, val mimeType: String?)

/** [score] is what the teacher shows, such as "14 / 20", or null when there is no grade yet. */
data class Grade(val id: String, val title: String, val score: String?, val due: Instant?)

/** The file is a video, which plays without downloading it first. */
class IsVideo(val name: String) : IOException()

/** The space that the student gave Toledo files is used up. */
class NoRoom : IOException()

/** Where a video plays from, with the login cookies for that address. */
data class VideoStream(val url: String, val cookie: String?)

/** A video as a file to share. [name] ends in its type. The [size] is in bytes, or 0 when the site doesn't say. */
data class VideoFile(val url: String, val name: String, val size: Long) {
    val type get() = name.substringAfterLast('.', "mp4").uppercase()
}

class NotSignedIn : IOException("Not signed in to Toledo")

/** Toledo has it, but the phone doesn't. */
class NotKept : IOException("Not kept on this phone")

class ToledoRefused(val code: Int) : IOException("Toledo answered $code") {
    /** The problem is at Toledo itself, such as during maintenance. */
    val down get() = code >= 500
}

/**
 * Reads the student's own Toledo data through Blackboard's documented REST API, with the login
 * that the student did on KU Leuven's page. [cookies] gives the login cookies for an address.
 * With [kept], every answer is also kept on the phone. When [offline], only what was kept is read, and [onRead] hears
 * the address of each answer.
 */
class Toledo(
    private val cookies: (String) -> String?, private val base: String = SITE, private val portalBase: String = PORTAL,
    private val kept: Kept? = null, private val offline: Boolean = false, private val onRead: (String) -> Unit = {},
) {
    private val api = "$base/learn/api/public"

    suspend fun userId(): String = get("$api/v1/users/me").getString("id")

    /** When Toledo last answered. */
    val keptAt get() = kept?.date("$api/v1/users/me")

    suspend fun courses(userId: String): List<Course> =
        pages("$api/v1/users/$userId/courses?expand=course&limit=100").mapNotNull { membership ->
            val course = membership.optJSONObject("course") ?: return@mapNotNull null
            if (!membership.isAvailable() || !course.isAvailable()) return@mapNotNull null
            Course(
                id = course.getString("id"),
                name = course.text("name") ?: return@mapNotNull null,
                code = course.text("courseId").orEmpty(),
                community = course.optBoolean("organization"),
                lastOpened = membership.time("lastAccessed"),
            )
        }.sortedByDescending { it.lastOpened ?: Instant.EPOCH }

    suspend fun announcements(course: Course, limit: Int = 50): List<Announcement> =
        get("$api/v1/courses/${course.id}/announcements?limit=$limit").results().map {
            Announcement(
                id = it.getString("id"),
                course = course.name,
                title = it.text("title") ?: "Announcement",
                html = it.html("body"),
                posted = it.time("created") ?: it.time("modified"),
            )
        }.sortedByDescending { it.posted ?: Instant.EPOCH }

    /** The top level of a course, or the inside of [folder]. */
    suspend fun contents(courseId: String, folder: String? = null): List<ContentItem> {
        val path = if (folder == null) "contents" else "contents/$folder/children"
        return pages("$api/v1/courses/$courseId/$path?limit=100").filter { it.isAvailable() }.map {
            val handler = it.optJSONObject("contentHandler")
            val title = it.text("title") ?: "Untitled"
            // One recording, as a link of its own.
            val recording = handler?.let { Gallery.player(it.toString()) }
            val kind = if (recording != null) ContentKind.LINK else kind(handler?.text("id").orEmpty().lowercase(), title, it.optBoolean("hasChildren"))
            ContentItem(
                id = it.getString("id"),
                // Teachers mostly leave the name "Kaltura Media Gallery".
                title = if (kind == ContentKind.RECORDINGS && "kaltura" in title.lowercase()) t("Lesson recordings", "Lesopnames", "Enregistrements des cours") else title,
                html = it.html("body").ifBlank { it.html("description") },
                kind = kind,
                url = recording ?: handler?.text("url"),
                modified = it.time("modified"),
            )
        }
    }

    private fun kind(handler: String, title: String, hasChildren: Boolean) = when {
        "blti" in handler && ("kalturamediagallery" in handler || "media gallery" in title.lowercase()) -> ContentKind.RECORDINGS
        // Ultra stores a page as a folder with one hidden "ultraDocumentBody" child.
        "folder" in handler || "lesson" in handler || hasChildren -> ContentKind.FOLDER
        "externallink" in handler -> ContentKind.LINK
        "document" in handler || "blankpage" in handler -> ContentKind.DOCUMENT
        "x-bb-file" in handler -> ContentKind.FILE
        "asmt" in handler || "assignment" in handler || "test" in handler -> ContentKind.TASK
        else -> ContentKind.OTHER
    }

    suspend fun attachments(courseId: String, contentId: String): List<Attachment> = try {
        get("$api/v1/courses/$courseId/contents/$contentId/attachments").results().map {
            Attachment(it.getString("id"), it.text("fileName") ?: "File", it.text("mimeType"))
        }
    } catch (e: ToledoRefused) {
        // Blackboard refuses this for content that can't have attachments, such as the text of an Ultra page.
        if (e.code in setOf(400, 403, 404)) emptyList() else throw e
    }

    fun attachmentUrl(courseId: String, contentId: String, attachmentId: String) =
        "$api/v1/courses/$courseId/contents/$contentId/attachments/$attachmentId/download"

    suspend fun grades(courseId: String, userId: String): List<Grade> {
        val scores = pages("$api/v2/courses/$courseId/gradebook/users/$userId?limit=100").associateBy { it.text("columnId") }
        return pages("$api/v2/courses/$courseId/gradebook/columns?limit=100").map { column ->
            val id = column.getString("id")
            val possible = column.optJSONObject("score")?.number("possible")
            Grade(
                id = id,
                title = column.text("displayName") ?: column.text("name") ?: "Grade",
                score = scores[id]?.let { shownScore(it, possible) },
                due = column.optJSONObject("grading")?.time("due"),
            )
        }
    }

    private fun shownScore(grade: JSONObject, possible: Double?): String? {
        val shown = grade.optJSONObject("displayGrade")
        val text = shown?.text("text") ?: grade.text("text")
        val score = shown?.number("score") ?: grade.number("score")
        return when {
            score != null && possible != null && possible > 0 -> "${score.short()} / ${possible.short()}"
            !text.isNullOrBlank() -> text
            else -> score?.short()
        }
    }

    /**
     * Deadlines and other calendar items. Blackboard refuses more than 16 weeks per request, counted in Belgian
     * time, so 16 whole weeks are an hour too long when summer time starts in between.
     */
    suspend fun calendar(from: Instant, zone: ZoneId = ZoneId.systemDefault()): List<CalendarEntry> {
        val since = from.truncatedTo(ChronoUnit.SECONDS)
        val until = since.plus(15 * 7L, ChronoUnit.DAYS)
        return pages("$api/v1/calendars/items?since=$since&until=$until&limit=200").mapNotNull {
            val end = it.time("end") ?: return@mapNotNull null
            val start = it.time("start") ?: end
            val deadline = it.text("type") == "GradebookColumn"
            CalendarEntry(
                title = it.text("title") ?: "Untitled",
                start = (if (deadline) end else start).atZone(zone).toLocalDateTime(),
                end = end.atZone(zone).toLocalDateTime(),
                location = it.text("location") ?: it.text("calendarName"),
                source = CalendarSource.TOLEDO,
            )
        }.sortedBy { it.start }
    }

    private fun guessName(address: URL, connection: HttpURLConnection) = URLUtil.guessFileName(
        address.toString(), connection.getHeaderField("Content-Disposition"), connection.contentType?.substringBefore(';'),
    )

    /**
     * Saves the file at [url] in [folder]. Before downloading, it stops with
     * [IsVideo] without [videos], and with [NoRoom] when the file is larger than [room].
     * A presentation becomes a PDF, or stays as it is when Toledo has no PDF of it.
     */
    suspend fun download(url: String, folder: File, name: String? = null, videos: Boolean = true, room: Long = Long.MAX_VALUE, onProgress: (Long) -> Unit = {}): File = withContext(Dispatchers.IO) {
        if (offline) return@withContext kept?.file(url) ?: throw NotKept()
        fun save(connection: HttpURLConnection, target: File): File {
            if (!videos && (Kept.isVideo(target.name) || connection.contentType.orEmpty().startsWith("video/"))) throw IsVideo(target.name)
            if (connection.contentLengthLong > room) throw NoRoom()
            folder.mkdirs()
            // A file that's only half there would pass for a whole one.
            val part = File(folder, "${target.name}.part")
            try {
                connection.inputStream.use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            ensureActive()
                            output.write(buffer, 0, count)
                            done += count
                            onProgress(done)
                        }
                    }
                }
                if (!part.renameTo(target)) throw IOException("Couldn't save the file")
            } finally {
                part.delete()
            }
            return target
        }
        fun target(address: URL, connection: HttpURLConnection) = File(folder, safeName(name ?: guessName(address, connection)))
        val file = try {
            val hops = mutableListOf<URL>()
            var slides = ""
            follow(url, hops::add) { address, connection ->
                val target = target(address, connection)
                if (isSlides(target.name) && !Archive.isFile(url)) null.also { slides = target.nameWithoutExtension } else save(connection, target)
            }
                ?: slidesPdf(url, hops)?.let { pdf -> quietly { follow(pdf) { _, connection -> save(connection, File(folder, "$slides.pdf")) } } }
                ?: follow(url) { address, connection -> save(connection, target(address, connection)) }
        } catch (e: IsVideo) {
            throw e
        } catch (e: IOException) {
            return@withContext kept?.file(url) ?: throw e
        }
        // The student can have logged out in the meantime.
        ensureActive()
        kept?.keep(url, file) ?: file
    }

    /**
     * The address of the PDF that Toledo's own viewer shows for the presentation at [url], or null when there is none.
     * [hops] are the addresses that the presentation itself came from.
     */
    private suspend fun slidesPdf(url: String, hops: List<URL>): String? = try {
        val stored = ATTACHMENT.find(url)?.groupValues?.get(1)?.let { item ->
            quietly { JSONObject(follow(url.substringBefore("/learn/") + "/learn/api/v1/$item") { _, it -> it.text() }) }
                ?.optJSONObject("contentDetail")?.optJSONObject("resource/x-bb-file")?.optJSONObject("file")?.text("permanentUrl")
                ?.let { URL(URL(base), it) }
        } ?: hops.firstOrNull { it.host == URL(base).host && it.path.startsWith("/bbcswebdav/") }
        stored?.let { file ->
            val viewer = follow("$base${file.path}?$VIEWER") { address, _ -> address }
            // The viewer gets these still encoded.
            val about = viewer.query.orEmpty().split('&').associate { it.substringBefore('=') to it.substringAfter('=', "") }
            val tenant = about["tenantId"]
            val hash = about["hash"]
            val original = about["originalUrl"]
            if (tenant == null || hash == null || original == null || !isViewer(viewer)) null
            else converted(URL(viewer, "/api/v1/tenants/$tenant/documents/$hash?url=$original").toString())
        }
    } catch (e: NotSignedIn) {
        throw e
    } catch (_: IOException) {
        null
    } catch (_: JSONException) {
        null
    }

    /** The viewer makes the PDF when someone opens the file for the first time, which takes a while. */
    private suspend fun converted(first: String): String? {
        var address = first
        for (wait in CONVERTING) {
            val answer = JSONObject(follow(address) { _, connection -> connection.text() })
            val urls = answer.optJSONObject("urls")
            when (answer.text("status")) {
                "done" -> return urls?.text("pdf")
                "converting" -> address = URL(URL(address), urls?.text("poll") ?: return null).toString()
                else -> return null
            }
            delay(wait)
        }
        return null
    }

    private fun isViewer(url: URL) = url.host.endsWith(".blackboard.com") || url.host == URL(base).host

    private fun HttpURLConnection.text() = inputStream.bufferedReader().use { it.readText() }

    private inline fun <T> quietly(load: () -> T): T? = try {
        load()
    } catch (e: NotSignedIn) {
        throw e
    } catch (_: IOException) {
        null
    } catch (_: JSONException) {
        null
    }

    /** Finds the address that a video plays from. */
    suspend fun stream(url: String): VideoStream = withContext(Dispatchers.IO) {
        follow(url) { address, _ -> VideoStream(address.toString(), cookies(address.toString())) }
    }

    /** How many bytes the file at [url] has, or 0 when the site doesn't say. */
    suspend fun size(url: String): Long = withContext(Dispatchers.IO) { follow(url) { _, connection -> maxOf(connection.contentLengthLong, 0) } }

    /** Opens [url]. Follows redirects itself, so cookies only go to their own site. [onHop] hears each address. */
    private fun <T> follow(url: String, onHop: (URL) -> Unit = {}, read: (URL, HttpURLConnection) -> T): T {
        var address = URL(url)
        repeat(MAX_REDIRECTS) {
            onHop(address)
            val connection = connect(address)
            try {
                when (connection.responseCode) {
                    200 -> return read(address, connection)
                    in 301..308 -> {
                        val next = URL(address, connection.getHeaderField("Location") ?: throw IOException("No address"))
                        if (next.protocol != "https" && next.host != address.host) throw IOException("Insecure redirect")
                        // Otherwise the login page would be saved as the file.
                        if (next.host == "idp.kuleuven.be" || "/oidc/" in next.path) throw NotSignedIn()
                        address = next
                    }
                    401 -> throw NotSignedIn()
                    else -> throw IOException("HTTP ${connection.responseCode}")
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    /** The start page has no texts of updates, only their titles. Its course numbers differ from Blackboard's. */
    suspend fun portal(): Portal {
        val enrolled = portalList("enrollments").filter { it.optBoolean("available", true) }
        // Courses of earlier years stay in the list. Year 0 is for what isn't tied to a year.
        val year = enrolled.maxOfOrNull { it.optInt("academicYear") } ?: 0
        val courses = enrolled.filter { it.optInt("academicYear") in setOf(0, year) }.sortedByDescending { it.optBoolean("favorite") }.mapNotNull {
            val name = it.text("title") ?: return@mapNotNull null
            Course(it.text("learningUnitId") ?: name, name, it.text("learningUnitId").orEmpty(), community = it.text("type") == "community", lastOpened = null)
        }.distinctBy { it.id }
        val updates = portalList("events").filter { !it.optBoolean("dismissed") }.mapNotNull {
            val title = it.text("title") ?: return@mapNotNull null
            ToledoUpdate(
                it.text("id") ?: title, title, it.text("source").orEmpty(), it.text("sourceId"), updateKind(it),
                it.optLong("date").takeIf { ms -> ms > 0 }?.let(Instant::ofEpochMilli), it.optBoolean("read"),
            )
        }.distinctBy { it.id }.sortedByDescending { it.posted ?: Instant.EPOCH }.take(MAX_UPDATES)
        // Without this number, the rest is still useful.
        val mail = try {
            JSONObject(getText("$portalBase/portal/api/emails/unread")).number("value")?.toInt()
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
        return Portal(courses, updates, mail)
    }

    private fun updateKind(event: JSONObject) = when (event.text("subType")) {
        "announcement" -> UpdateKind.ANNOUNCEMENT
        "content" -> UpdateKind.CONTENT
        "due" -> UpdateKind.DEADLINE
        "gradebook" -> UpdateKind.GRADE
        "test" -> UpdateKind.TEST
        "course_message" -> UpdateKind.MESSAGE
        else -> if (event.text("eventType") == "message") UpdateKind.MESSAGE else UpdateKind.OTHER
    }

    private suspend fun portalList(name: String): List<JSONObject> {
        val list = try {
            JSONArray(getText("$portalBase/portal/api/$name"))
        } catch (_: JSONException) {
            // The login page instead of the data.
            throw NotSignedIn()
        }
        return List(list.length()) { list.getJSONObject(it) }
    }

    private suspend fun pages(first: String): List<JSONObject> {
        val all = mutableListOf<JSONObject>()
        var next: String? = first
        repeat(MAX_PAGES) {
            val page = get(next ?: return all)
            all += page.results()
            next = page.optJSONObject("paging")?.text("nextPage")?.let { URL(URL(base), it).toString() }
        }
        return all
    }

    private suspend fun get(url: String) = JSONObject(getText(url))

    private suspend fun getText(url: String): String = withContext(Dispatchers.IO) {
        if (offline) return@withContext kept?.text(url)?.also { onRead(url) } ?: throw NotKept()
        val connection = connect(URL(url))
        try {
            when (val code = connection.responseCode) {
                200 -> connection.inputStream.bufferedReader().use { it.readText() }
                    // A login page isn't an answer.
                    .also { if (it.trimStart().firstOrNull() in setOf('{', '[')) kept?.keep(url, it) }
                401 -> throw NotSignedIn()
                else -> throw ToledoRefused(code)
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun connect(url: URL) = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        // The archive is slow.
        readTimeout = if (url.toString().startsWith(Archive.SITE)) 90_000 else 30_000
        instanceFollowRedirects = false
        cookies(url.toString())?.let { setRequestProperty("Cookie", it) }
    }

    companion object {
        private val ATTACHMENT = Regex("/learn/api/public/v1/(courses/[^/]+/contents/[^/]+)/attachments/")

        /** What Toledo itself adds to the address of a file to show it on the page. */
        private const val VIEWER = "locale=en_GB&isInlineRender=true&xythos-download=true&render=inline"

        /** The times between asking whether a PDF is ready: a minute and a half in all. */
        private val CONVERTING = listOf(500L, 1000, 1500, 2000, 3000, 4000, 6000, 8000, 10_000, 10_000, 15_000, 15_000, 15_000)

        fun isSlides(name: String) = name.substringAfterLast('.', "").lowercase() in setOf("ppt", "pptx", "pps", "ppsx")

        const val SITE = "https://ultra.edu.kuleuven.cloud"
        /** Sends the student to KU Leuven's login page, and back here afterwards. */
        const val LOGIN = "$SITE/ultra/course"
        /** KU Leuven's own start page for Toledo. It runs apart from [SITE], so it can work while that is down. */
        const val PORTAL = "https://toledo.kuleuven.be"
        /** The same start page, opened to log in to it. The app closes it when that is done. */
        const val PORTAL_LOGIN = "$PORTAL/portal/#/home"
        /**
         * Asks Toledo on its own page whether the student is logged in, and gives 200 if so. The address alone
         * doesn't tell, because an error page or an ended login can have the same one.
         */
        const val SIGNED_IN_SCRIPT = "(function(){try{var r=new XMLHttpRequest();r.open('GET','/learn/api/public/v1/users/me',false);r.send();return r.status}catch(e){return 0}})()"
        const val PORTAL_SIGNED_IN_SCRIPT = "(function(){try{var r=new XMLHttpRequest();r.open('GET','/portal/api/enrollments',false);r.send();return r.status==200&&r.responseText.trim().charAt(0)=='['?200:0}catch(e){return 0}})()"
        private const val MAX_REDIRECTS = 6
        private const val MAX_PAGES = 10
        private const val MAX_UPDATES = 50

        fun safeName(name: String) = name.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_").takeLast(120).ifBlank { "file" }

        fun courseUrl(courseId: String) = "$SITE/ultra/courses/${URLEncoder.encode(courseId, "UTF-8")}/outline"

        /** A page of a course in Toledo itself, for what the app can't show, such as a video. */
        fun pageUrl(courseId: String, contentId: String) = "$SITE/ultra/courses/$courseId/outline/edit/document/$contentId?courseId=$courseId&view=content"

        private fun Double.short() = if (this % 1.0 == 0.0) toLong().toString() else "%.1f".format(java.util.Locale.ROOT, this)

        private fun JSONObject.results(): List<JSONObject> =
            (optJSONArray("results") ?: JSONArray()).let { a -> List(a.length()) { a.getJSONObject(it) } }

        private fun JSONObject.text(key: String) = if (isNull(key)) null else optString(key).ifBlank { null }
        private fun JSONObject.number(key: String) = if (isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }
        private fun JSONObject.time(key: String) = text(key)?.let { runCatching { Instant.parse(it) }.getOrNull() }
        private fun JSONObject.isAvailable() = optJSONObject("availability")?.text("available") !in setOf("No", "Disabled")

        /** Text fields are plain HTML, or an object with the HTML in "rawText" in some versions. */
        private fun JSONObject.html(key: String) = optJSONObject(key)?.text("rawText") ?: text(key).orEmpty()
    }
}
