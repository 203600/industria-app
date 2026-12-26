package be.industriaapp.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.YearMonth

/** Network access. Only public Industria pages and calendar links the student entered. */
class Web {
    /**
     * Activities from this month and the next [months] - 1.
     * Throws [IOException] when a page fails or activities are listed but none can be read.
     */
    suspend fun events(from: YearMonth, months: Int = 4): List<IndustriaEvent> = withContext(Dispatchers.IO) {
        val ids = (0 until months).flatMap { offset ->
            EventParser.listIds(page("https://app.industria.be/activities/?month=${from.plusMonths(offset.toLong())}"))
        }.distinct()
        val events = ids.mapNotNull { EventParser.detail(it, page("https://app.industria.be/activities/$it/")) }
        if (ids.isNotEmpty() && events.isEmpty()) throw IOException("Activity pages could not be read")
        events.sortedBy { it.start }
    }

    /**
     * Ids of the activities the student signed up for, or null when [cookie] is not logged in.
     * The site sends visitors without a login from this page to its welcome page.
     */
    suspend fun signUps(cookie: String): Set<Int>? = withContext(Dispatchers.IO) {
        val response = Jsoup.connect(SIGN_UPS).header("Cookie", cookie).timeout(15_000).execute()
        if (response.url().path.trimEnd('/') != URL(SIGN_UPS).path.trimEnd('/')) null
        else EventParser.listIds(response.parse()).toSet()
    }

    /** The student's own shifts, or null when [cookie] is not logged in. */
    suspend fun shifts(cookie: String): MyShifts? = withContext(Dispatchers.IO) {
        fun load(url: String): Document? {
            val response = Jsoup.connect(url).header("Cookie", cookie).timeout(15_000).execute()
            return response.parse().takeIf { response.url().path.trimEnd('/') == URL(SHIFTS).path.trimEnd('/') }
        }
        val page = load(SHIFTS) ?: return@withContext null
        val first = ShiftParser.parse(page)
        val more = ShiftParser.activityIds(page).take(MAX_SHIFT_PAGES).mapNotNull { load("$SHIFTS?a=$it") }
        MyShifts(first.points, (first.shifts + more.flatMap { ShiftParser.parse(it).shifts }).distinct().sortedBy { it.start })
    }

    /** Every coming shift for Industria. Throws [IOException] when [cookie] is not logged in. */
    suspend fun openShifts(cookie: String): List<OpenShift> = withContext(Dispatchers.IO) {
        // The page only shows the shifts of activities that are picked.
        ShiftParser.activityIds(ownPage(ALL_SHIFTS, cookie)).take(MAX_SHIFT_PAGES)
            .flatMap { CrewParser.shifts(ownPage("$ALL_SHIFTS?a=$it", cookie), it) }
    }

    /** What the student can get for crew points. Throws [IOException] when [cookie] is not logged in. */
    suspend fun rewards(cookie: String): List<Reward> = withContext(Dispatchers.IO) { CrewParser.rewards(ownPage(REWARDS, cookie)) }

    private fun ownPage(url: String, cookie: String): Document {
        val response = Jsoup.connect(url).header("Cookie", cookie).timeout(15_000).execute()
        if (response.url().path.trimEnd('/') != URL(url).path.trimEnd('/')) throw IOException("Not logged in")
        return response.parse()
    }

    /** What the student's account page says. Null when [cookie] is not logged in. [figures] reads [Figure.FILE]. */
    suspend fun account(cookie: String, current: Int, figures: () -> String): Account? = withContext(Dispatchers.IO) {
        val response = Jsoup.connect(ACCOUNT).header("Cookie", cookie).timeout(15_000).execute()
        // Visitors without a login end up on the welcome page.
        if (response.url().path.trimEnd('/').isEmpty() || "login" in response.url().path) null
        else response.parse().let { Account(MembershipParser.year(it, current), MembershipParser.isAdmin(it), Figure.of(it, figures())) }
    }

    private fun page(url: String): Document = Jsoup.connect(url).timeout(15_000).get()

    suspend fun calendar(link: String): String = withContext(Dispatchers.IO) {
        val connection = URL(link).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        try {
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            val bytes = connection.inputStream.use { it.readUpTo(MAX_FEED_BYTES) }
            val text = bytes.toString(Charsets.UTF_8)
            if ("BEGIN:VCALENDAR" !in text) throw IOException("Not a calendar feed")
            text
        } finally {
            connection.disconnect()
        }
    }

    private fun java.io.InputStream.readUpTo(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            out.write(buffer, 0, n)
            if (out.size() > limit) throw IOException("Calendar feed is too large")
        }
    }

    companion object {
        const val ACCOUNT_SITE = "https://app.industria.be"
        const val SIGN_UPS = "$ACCOUNT_SITE/activities/me/"
        const val SHIFTS = "$ACCOUNT_SITE/shifts/me/"
        private const val ALL_SHIFTS = "$ACCOUNT_SITE/shifts/"
        private const val REWARDS = "$ACCOUNT_SITE/shifts/rewards/"
        const val ACCOUNT = "$ACCOUNT_SITE/user/"
        private const val MAX_SHIFT_PAGES = 10
        private const val MAX_FEED_BYTES = 8 * 1024 * 1024

        /** Cleans up a pasted calendar link. Null when it is not a secure web address. */
        fun normaliseLink(input: String): String? {
            val link = input.trim().replaceFirst(Regex("^webcals?://", RegexOption.IGNORE_CASE), "https://")
            val url = runCatching { java.net.URI(link) }.getOrNull() ?: return null
            return link.takeIf { url.scheme.equals("https", ignoreCase = true) && !url.host.isNullOrEmpty() }
        }
    }
}
