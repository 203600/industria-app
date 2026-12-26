package be.industriaapp

import android.app.Application
import android.webkit.CookieManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import be.industriaapp.data.Announcement
import be.industriaapp.data.CalendarEntry
import be.industriaapp.data.Course
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.Portal
import be.industriaapp.data.Store
import be.industriaapp.data.Toledo
import be.industriaapp.data.ToledoRefused
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit

data class ToledoState(
    /** Null until the student has logged in on this phone. */
    val userId: String? = null,
    val courses: List<Course> = emptyList(),
    val news: List<Announcement> = emptyList(),
    val calendar: List<CalendarEntry> = emptyList(),
    val loading: Boolean = false,
    /** The student was logged in before, but Toledo ended the session. */
    val expired: Boolean = false,
    val failed: Boolean = false,
    /** It failed because Toledo itself has a problem. */
    val down: Boolean = false,
    /** From Toledo's start page, only while [down]. */
    val portal: Portal? = null,
) {
    val signedIn get() = userId != null
}

/** The student's Toledo data. It stays in memory, except for deadlines and for course files the student opens. */
class ToledoModel(application: Application) : AndroidViewModel(application) {
    private val cookies get() = CookieManager.getInstance()
    private val prefs = application.getSharedPreferences("toledo", 0)
    private val store = Store(application)
    private val folder = File(application.cacheDir, "downloads")
    val api = Toledo({ cookies.getCookie(it) })

    private val mutable = MutableStateFlow(ToledoState())
    val state = mutable.asStateFlow()

    init {
        folder.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 24 * 3600_000 }?.forEach { it.delete() }
        if (prefs.getBoolean("used", false)) refresh()
    }

    fun refresh() {
        if (state.value.loading) return
        mutable.update { it.copy(loading = true, failed = false, down = false) }
        viewModelScope.launch {
            try {
                val userId = api.userId()
                prefs.edit().putBoolean("used", true).apply()
                val courses = api.courses(userId)
                mutable.update { it.copy(userId = userId, courses = courses, expired = false, portal = null) }
                coroutineScope {
                    val calendar = async { quietly { api.calendar(Instant.now().minus(1, ChronoUnit.DAYS)) } }
                    val news = courses.take(NEWS_COURSES).map { async { quietly { api.announcements(it, 5) } } }
                    val allNews = news.awaitAll().filterNotNull().flatten().sortedByDescending { it.posted ?: Instant.EPOCH }
                    calendar.await()?.let { store.deadlines = it }
                    mutable.update { it.copy(news = allNews.take(20), calendar = calendar.await() ?: it.calendar) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: NotSignedIn) {
                mutable.value = ToledoState(expired = prefs.getBoolean("used", false))
            } catch (e: Exception) {
                val down = (e as? ToledoRefused)?.down == true
                val portal = if (down) quietly { api.portal() } else null
                if (portal != null) prefs.edit().putBoolean("used", true).apply()
                mutable.update { it.copy(failed = true, down = down, portal = portal) }
            }
            mutable.update { it.copy(loading = false) }
        }
    }

    suspend fun download(url: String, name: String?): File = api.download(url, folder, name)

    fun logOut() {
        clearCookies(Toledo.SITE, Toledo.PORTAL, Toledo.PORTAL_LOGIN, "https://www.kuleuven.be", "https://idp.kuleuven.be/idp/")
        prefs.edit().clear().apply()
        folder.deleteRecursively()
        store.deadlines = emptyList()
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
