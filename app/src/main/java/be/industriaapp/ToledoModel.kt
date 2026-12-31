package be.industriaapp

import android.app.Application
import android.webkit.CookieManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import be.industriaapp.data.Announcement
import be.industriaapp.data.Archive
import be.industriaapp.data.CalendarEntry
import be.industriaapp.data.Course
import be.industriaapp.data.NoRoom
import be.industriaapp.data.Gallery
import be.industriaapp.data.Kept
import be.industriaapp.data.IsVideo
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.OldCourses
import be.industriaapp.data.Portal
import be.industriaapp.data.Store
import be.industriaapp.data.Toledo
import be.industriaapp.data.ToledoRefused
import be.industriaapp.data.ToledoUpdate
import be.industriaapp.data.UpdateKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.temporal.ChronoUnit

data class ToledoState(
    /** Null until the student has logged in on this phone. Without a login now, the rest is what was kept. */
    val userId: String? = null,
    val courses: List<Course> = emptyList(),
    /** Courses that Toledo no longer gives the student, as they were kept on the phone. */
    val old: List<Course> = emptyList(),
    val news: List<Announcement> = emptyList(),
    val calendar: List<CalendarEntry> = emptyList(),
    /** Toledo answered, but not with the deadlines. */
    val calendarFailed: Boolean = false,
    val loading: Boolean = false,
    /** The student was logged in before, but Toledo ended the session. */
    val expired: Boolean = false,
    val failed: Boolean = false,
    /** It failed because Toledo itself has a problem. */
    val down: Boolean = false,
    /** From Toledo's start page, which has its own login. */
    val portal: Portal? = null,
    /** The app should try to log in to the start page out of sight, see PortalImport. */
    val portalLogin: Boolean = false,
    /** Toledo accepted the login since the app started. */
    val signedIn: Boolean = userId != null,
    /** When Toledo last answered, for what was kept. */
    val keptAt: Instant? = null,
    /** From KU Leuven's temporary archive. Null when the student isn't logged in there. */
    val archive: List<Course>? = null,
    /** The course whose files the app is saving because the student asked, and how many it has. */
    val saving: Pair<String, Int>? = null,
) {
    /** There are courses to show, maybe from an earlier time. */
    val known get() = userId != null

    /** What the app has of every course, also of [old] ones. */
    val every get() = courses + old + archive.orEmpty()

    /** Toledo can't be read now, so this shows what was kept on the phone. */
    val offline get() = known && (!signedIn || failed)

    /** The archive has older files, so it's only for when Toledo can't be read. */
    val archived get() = if (signedIn && !failed) emptyList() else archive.orEmpty()

    /** Without the announcements that [news] already has, with their text. */
    val updates: List<ToledoUpdate> get() {
        val titles = news.map { it.title }.toSet()
        return portal?.updates.orEmpty().filter { it.kind != UpdateKind.ANNOUNCEMENT || it.title !in titles }
    }

    /** The course that [update] is about, when Blackboard gave the courses. */
    fun course(update: ToledoUpdate) = courses.find { it.code == update.courseCode } ?: courses.find { it.name == update.course } ?: archived.find { it.code == update.courseCode || it.name == update.course }
}

/** The student's Toledo data. What Toledo answered and the files the student opened stay on the phone until they log out. */
class ToledoModel(application: Application) : AndroidViewModel(application) {
    private val cookies get() = CookieManager.getInstance()
    private val prefs = application.getSharedPreferences("toledo", 0)
    private val store = Store(application)
    private val folder = File(application.cacheDir, "downloads")
    private val kept = ToledoSaver.kept(application)
    val api = Toledo({ cookies.getCookie(it) }, kept = kept)
    val archive = Archive({ cookies.getCookie(it) }, kept)
    val gallery = GalleryReader(application, kept)
    private val oldCourses = OldCourses(kept)
    private val saved = Toledo({ null }, kept = kept, offline = true)

    private val mutable = MutableStateFlow(ToledoState())
    val state = mutable.asStateFlow()

    init {
        folder.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 24 * 3600_000 }?.forEach { it.deleteRecursively() }
        if (prefs.getBoolean("used", false)) viewModelScope.launch {
            showSaved()
            refresh()
        }
    }

    private suspend fun loadArchive() {
        val courses = try {
            archive.courses()
        } catch (_: NotSignedIn) {
            null
        } catch (_: IOException) {
            return
        }
        if (courses != null) prefs.edit().putBoolean("used", true).apply()
        mutable.update { it.copy(archive = courses) }
    }

    /** What was kept, until Toledo answers. */
    private suspend fun showSaved() {
        val portal = quietly { saved.portal() }
        val userId = quietly { saved.userId() }
        val courses = userId?.let { quietly { saved.courses(it) } }
        val old = if (courses == null) emptyList() else findOld(courses)
        val news = courses.orEmpty().take(NEWS_COURSES).mapNotNull { quietly { saved.announcements(it, NEWS_EACH) } }
        mutable.update {
            it.copy(
                // The number of unread emails changes all the time.
                portal = portal?.copy(unreadMail = null), userId = userId.takeIf { courses != null }, courses = courses.orEmpty(), old = old,
                news = latest(news), calendar = store.deadlines, signedIn = false, keptAt = saved.keptAt,
            )
        }
    }

    /** The old courses that something was kept of. */
    private suspend fun findOld(courses: List<Course>) = withContext(Dispatchers.IO) { oldCourses.without(courses) }.filter { quietly { saved.contents(it.id) } != null }

    /** Holds on to the files of courses that are no longer there. */
    private suspend fun updateOld(before: List<Course>, courses: List<Course>, userId: String): List<Course> = withContext(Dispatchers.IO) {
        oldCourses.remember(courses, before)
        findOld(courses).onEach { if (!kept.holds(it.id)) kept.hold(it.id, ToledoSaver.everything(it, userId, kept)) }
    }

    /** Removes what the phone has of an old course. The student's own notes stay. */
    fun deleteOld(course: Course) {
        val userId = state.value.userId
        mutable.update { it.copy(old = it.old - course) }
        viewModelScope.launch(Dispatchers.IO) {
            val all = ToledoSaver.everything(course, userId, kept)
            oldCourses.forget(course.id)
            (all + Gallery.url(course.id)).forEach(kept::remove)
        }
    }

    private fun latest(news: List<List<Announcement>>) = news.flatten().sortedByDescending { it.posted ?: Instant.EPOCH }.take(20)

    /** Reads Toledo, or what was kept when that isn't possible. While Toledo is down, what was kept comes first, because it can take long to fail. */
    suspend fun <T> read(old: Boolean = false, block: suspend Toledo.() -> T): T {
        if (old) return saved.block()
        if (!state.value.offline) return try {
            api.block()
        } catch (e: IOException) {
            if (e is NotSignedIn) mutable.update { it.copy(signedIn = false, expired = true) }
            quietly { saved.block() } ?: throw e
        }
        return quietly { saved.block() } ?: api.block()
    }

    private var triedPortalLogin = false

    private fun loadPortal() {
        viewModelScope.launch {
            try {
                val portal = api.portal()
                prefs.edit().putBoolean("used", true).apply()
                // What is on screen here needs no notification.
                store.toledoKnown = portal.updates.map { it.id }.toSet()
                store.toledoLoginAsked = false
                mutable.update { it.copy(portal = portal, portalLogin = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: NotSignedIn) {
                mutable.update { it.copy(portal = null, portalLogin = !triedPortalLogin) }
            } catch (_: Exception) {
                // The last version stays.
            }
        }
    }

    /** The app tried to log in to the start page. */
    fun portalLoginDone(worked: Boolean) {
        triedPortalLogin = true
        mutable.update { it.copy(portalLogin = false) }
        if (worked) loadPortal()
    }

    /** Before the first login, so that a student doesn't end up on a login page that is down. */
    fun checkToledo() {
        if (prefs.getBoolean("used", false) || state.value.loading || state.value.failed) return
        viewModelScope.launch {
            try {
                api.userId()
                refresh()
            } catch (e: ToledoRefused) {
                if (e.down) mutable.update { if (it.loading) it else it.copy(failed = true, down = true) }
            } catch (_: IOException) {
                // The student can still try to log in.
            }
        }
    }

    fun refresh() {
        if (state.value.loading) return
        loadPortal()
        mutable.update { it.copy(loading = true, failed = false, down = false) }
        viewModelScope.launch {
            try {
                val userId = api.userId()
                prefs.edit().putBoolean("used", true).apply()
                // Someone else logged in on this phone.
                val sameUser = state.value.userId.let { it == null || it == userId }
                if (!sameUser) {
                    ToledoSaver.stop(getApplication())
                    kept.clear()
                    Watched(getApplication()).clear()
                }
                val before = if (sameUser) state.value.courses else emptyList()
                val courses = api.courses(userId)
                val old = updateOld(before, courses, userId)
                mutable.update { it.copy(userId = userId, courses = courses, old = old, expired = false, signedIn = true, keptAt = Instant.now()) }
                coroutineScope {
                    val calendar = async { quietly { api.calendar(Instant.now().minus(1, ChronoUnit.DAYS)) } }
                    val news = courses.take(NEWS_COURSES).map { async { quietly { api.announcements(it, NEWS_EACH) } } }
                    val allNews = latest(news.awaitAll().filterNotNull())
                    calendar.await()?.let { store.deadlines = it }
                    mutable.update { it.copy(news = allNews, calendar = calendar.await() ?: it.calendar, calendarFailed = calendar.await() == null) }
                }
                ToledoSaver.schedule(getApplication())
            } catch (e: CancellationException) {
                throw e
            } catch (_: NotSignedIn) {
                mutable.update { it.copy(expired = prefs.getBoolean("used", false), signedIn = false) }
            } catch (e: Exception) {
                mutable.update { it.copy(failed = true, down = (e as? ToledoRefused)?.down == true) }
                loadArchive()
            }
            mutable.update { it.copy(loading = false) }
        }
    }

    /** Stops with [IsVideo] when it's a video, unless the student asks for the whole [videos]. */
    suspend fun download(url: String, name: String?, videos: Boolean = false, old: Boolean = false): File {
        val file = read(old) { download(url, folder, name, videos) }
        // One that was kept, without internet.
        return if (!videos && Kept.isVideo(file.name)) throw IsVideo(file.name) else file
    }

    suspend fun usedSpace(): Long = withContext(Dispatchers.IO) { kept.size() }

    /** After the student changed the settings for saving courses. */
    fun saveSettingsChanged() {
        if (state.value.signedIn) ToledoSaver.schedule(getApplication())
        val videos = Store(getApplication()).settings.toledoSaveVideos
        viewModelScope.launch(Dispatchers.IO) {
            if (!videos) kept.removeVideos()
            kept.makeRoom()
        }
    }

    private var saving: Job? = null

    /** Saves all files of one course. Gives a message for the student when it stops. */
    fun save(course: Course, onDone: (String) -> Unit) {
        if (saving?.isActive == true) return
        saving = viewModelScope.launch {
            var count = 0
            mutable.update { it.copy(saving = course.id to 0) }
            val saver = ToledoSaver(api, archive, kept, File(folder, "saving")) { files ->
                count = files
                mutable.update { it.copy(saving = course.id to files) }
            }
            val message = try {
                withContext(Dispatchers.IO) {
                    val fits = saver.save(course, state.value.userId)
                    val videosFit = !Store(getApplication()).settings.toledoSaveVideos || saver.save(course, state.value.userId, videos = true)
                    if (!fits || !videosFit) throw NoRoom()
                }
                t("Files on your phone: $count", "Bestanden op je telefoon: $count", "Fichiers sur ton téléphone : $count")
            } catch (_: NotSignedIn) {
                t("Log in to the archive again, then try once more", "Log opnieuw in bij het archief en probeer nog eens", "Reconnecte-toi aux archives, puis réessaie")
            } catch (_: NoRoom) {
                t("There's no more space for Toledo files. You can change that in the settings.", "Er is geen plaats meer voor Toledo-bestanden. Dat kun je aanpassen in de instellingen.", "Il n'y a plus de place pour les fichiers Toledo. Tu peux changer cela dans les réglages.")
            } catch (_: IOException) {
                t("It stopped after $count files. Try again later to get the rest.", "Het stopte na $count bestanden. Probeer later opnieuw voor de rest.", "Arrêté après $count fichiers. Réessaie plus tard pour le reste.")
            } finally {
                mutable.update { it.copy(saving = null) }
            }
            onDone(message)
        }
    }

    fun logOut() {
        clearCookies(Toledo.SITE, Archive.SITE, Gallery.SITE, Toledo.PORTAL, Toledo.PORTAL_LOGIN, "https://www.kuleuven.be", "https://idp.kuleuven.be/idp/")
        prefs.edit().clear().apply()
        saving?.cancel()
        ToledoSaver.stop(getApplication())
        folder.deleteRecursively()
        kept.clear()
        Watched(getApplication()).clear()
        store.deadlines = emptyList()
        store.toledoKnown = null
        triedPortalLogin = false
        mutable.value = ToledoState()
    }

    /** One course that fails must not hide the others. */
    private suspend fun <T> quietly(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val NEWS_COURSES = 8
        const val NEWS_EACH = 5
    }
}

/** Ends the login for these sites only. Cookies can belong to a parent domain, so each level is cleared. */
fun clearCookies(vararg sites: String) {
    val manager = CookieManager.getInstance()
    for (site in sites) {
        val host = android.net.Uri.parse(site).host ?: continue
        val levels = generateSequence(host) { it.substringAfter('.', "") }.takeWhile { '.' in it }.toList()
        for (name in manager.getCookie(site).orEmpty().split(';').map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }) {
            for (path in listOf("/", "/idp", "/portal")) {
                manager.setCookie(site, "$name=; Max-Age=0; Path=$path; Secure")
                levels.forEach { manager.setCookie(site, "$name=; Max-Age=0; Path=$path; Domain=$it; Secure") }
            }
        }
    }
    manager.flush()
}
