package be.industriaapp

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.webkit.CookieManager
import be.industriaapp.data.Archive
import be.industriaapp.data.Attachment
import be.industriaapp.data.ContentItem
import be.industriaapp.data.ContentKind
import be.industriaapp.data.Course
import be.industriaapp.data.IsVideo
import be.industriaapp.data.Kept
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.SiteBusy
import be.industriaapp.data.Store
import be.industriaapp.data.Toledo
import be.industriaapp.data.ToledoRefused
import be.industriaapp.ui.isToledoFile
import be.industriaapp.ui.readableHtml
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jsoup.Jsoup
import java.io.File
import java.io.IOException
import java.time.Duration
import java.time.Instant

/** The space that the student gave Toledo files is used up. */
class NoRoom : IOException()

/**
 * Opens everything in a course, so that [kept] has it for later. Videos stay out. It goes one file at a time with
 * a [pause] in between, and skips the files that didn't change.
 */
class ToledoSaver(
    private val toledo: Toledo, private val archive: Archive, private val kept: Kept, private val folder: File,
    private val pause: Long = 300, private val onFile: (Int) -> Unit = {},
) {
    private var files = 0

    suspend fun save(course: Course, userId: String?) {
        files = 0
        if (!Archive.has(course.id)) {
            skipRefused { toledo.announcements(course) }
            if (userId != null) skipRefused { toledo.grades(course.id, userId) }
        }
        folder(course.id, null, 0)
    }

    private suspend fun folder(course: String, id: String?, depth: Int) {
        if (depth > MAX_DEPTH) return
        val items: List<ContentItem> = skipRefused { if (Archive.has(course)) archive.contents(course, id) else toledo.contents(course, id) }.orEmpty()
        for (item in items) {
            for (link in Jsoup.parse(readableHtml(item.html)).select("a[href]")) {
                // The text of a link isn't always the name of the file.
                if (isToledoFile(link.attr("href")) && !Kept.isVideo(link.text())) file(link.attr("href"), null, item)
            }
            when (item.kind) {
                ContentKind.FOLDER -> folder(course, item.id, depth + 1)
                ContentKind.DOCUMENT, ContentKind.FILE -> {
                    val attachments: List<Attachment> = skipRefused { if (Archive.has(course)) archive.attachments(course, item.id) else toledo.attachments(course, item.id) }.orEmpty()
                    for (it in attachments) file(if (Archive.has(course)) it.id else toledo.attachmentUrl(course, item.id, it.id), it.name, item)
                }
                else -> Unit
            }
        }
    }

    private suspend fun file(url: String, name: String?, item: ContentItem) {
        if (name != null && Kept.isVideo(name)) return
        val saved = kept.fileDate(url)
        if (saved == null || item.modified?.isAfter(saved) == true) {
            // Otherwise it would push out the files that the student opened.
            if (kept.room() < MIN_ROOM) throw NoRoom()
            val file = skipRefused { toledo.download(url, folder, name, videos = false) } ?: return
            // It was too large to keep.
            if (file.parentFile == folder) file.delete()
            delay(pause)
        }
        onFile(++files)
    }

    /** One item that Toledo doesn't give must not stop the rest. */
    private suspend fun <T> skipRefused(load: suspend () -> T): T? = try {
        load()
    } catch (e: NotSignedIn) {
        throw e
    } catch (e: SiteBusy) {
        throw e
    } catch (_: IsVideo) {
        null
    } catch (e: IOException) {
        if (e is ToledoRefused && !e.down) null else throw e
    }

    companion object {
        private const val MAX_DEPTH = 12
        private const val MIN_ROOM = 100_000_000L
        private const val JOB = 5

        fun kept(context: Context) = Kept(File(context.filesDir, "toledo")) { Store(context).settings.toledoSpace.let { if (it == 0) Long.MAX_VALUE else it * 1_000_000_000L } }

        /** The times that each course was last saved, by its id. */
        private fun times(context: Context) = context.getSharedPreferences("saved-courses", 0)

        /** Android runs this soon, also when the app is closed. */
        fun schedule(context: Context) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            val settings = Store(context).settings
            if (!settings.toledoSave) return jobs.cancel(JOB)
            val network = if (settings.toledoSaveMobile) JobInfo.NETWORK_TYPE_ANY else JobInfo.NETWORK_TYPE_UNMETERED
            if (jobs.getPendingJob(JOB)?.networkType == network) return
            jobs.schedule(
                JobInfo.Builder(JOB, ComponentName(context, SaveJob::class.java)).setRequiredNetworkType(network)
                    .setRequiresBatteryNotLow(true).setRequiresStorageNotLow(true).build(),
            )
        }

        fun stop(context: Context) {
            context.getSystemService(JobScheduler::class.java).cancel(JOB)
            times(context).edit().clear().apply()
        }

        /** Saves the courses that weren't saved in the last day. The archive isn't part of this, because KU Leuven asks to spare it. */
        suspend fun saveAll(context: Context, toledo: Toledo, archive: Archive, kept: Kept, now: Instant = Instant.now(), pause: Long = 300) {
            val saver = ToledoSaver(toledo, archive, kept, File(context.cacheDir, "saving"), pause)
            val times = times(context)
            val userId = toledo.userId()
            for (course in toledo.courses(userId).sortedBy { it.community }) {
                if (Duration.between(Instant.ofEpochMilli(times.getLong(course.id, 0)), now) < Duration.ofDays(1)) continue
                saver.save(course, userId)
                times.edit().putLong(course.id, now.toEpochMilli()).apply()
            }
        }
    }
}

class SaveJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val cookies = runCatching { CookieManager.getInstance() }.getOrNull() ?: return false
        work = CoroutineScope(Dispatchers.IO).launch {
            try {
                val kept = ToledoSaver.kept(applicationContext)
                ToledoSaver.saveAll(applicationContext, Toledo({ cookies.getCookie(it) }, kept = kept), Archive({ cookies.getCookie(it) }, kept), kept)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // It goes on from here the next time the app opens Toledo.
            }
            jobFinished(params, false)
        }
        return true
    }

    /** Android stops long jobs. The next one skips what is already there. */
    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }
}
