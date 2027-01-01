package be.industriaapp

import android.app.NotificationManager
import android.app.ActivityManager
import android.app.Application
import android.webkit.CookieManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import be.industriaapp.data.AppUpdate
import be.industriaapp.data.Account
import be.industriaapp.data.CalendarEntry
import be.industriaapp.data.CalendarParser
import be.industriaapp.data.CalendarSource
import be.industriaapp.data.Figure
import be.industriaapp.data.IndustriaEvent
import be.industriaapp.data.IndustriaPages
import be.industriaapp.data.MyShifts
import be.industriaapp.data.PersonalItem
import be.industriaapp.data.PrintCredit
import be.industriaapp.data.Settings
import be.industriaapp.data.Store
import be.industriaapp.data.Web
import be.industriaapp.ui.CrewSource
import be.industriaapp.data.Exam
import be.industriaapp.data.PhoneCalendars
import be.industriaapp.data.CircleRule
import be.industriaapp.data.PoepenGame
import be.industriaapp.data.Song
import be.industriaapp.data.WiezenGame
import be.industriaapp.data.snapshotEvents
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

enum class TimetableImportState { IDLE, LOADING, NO_LINK, FAILED }

data class AppState(
    val now: LocalDateTime = LocalDateTime.now(),
    val events: List<IndustriaEvent> = emptyList(),
    /** Null while the app still shows the activities it was shipped with. */
    val eventsUpdated: Instant? = null,
    val savedIds: Set<Int> = emptySet(),
    /** Activities the student signed up for. Null when not logged in to Industria. */
    val signUps: Set<Int>? = null,
    val shifts: MyShifts? = null,
    /** The academic year in which the student said to be a member, or 0. */
    val memberYear: Int = 0,
    /** The academic year of the membership on their Industria account, or 0 when unknown. */
    val accountYear: Int = 0,
    /** The student may open the administration of Industria's site. */
    val admin: Boolean = false,
    /** How their 3D figure looks, for praesidium members who are logged in. */
    val figure: String? = null,
    val calendar: List<CalendarEntry> = emptyList(),
    val personal: List<PersonalItem> = emptyList(),
    val linked: Set<CalendarSource> = emptySet(),
    val refreshing: Boolean = false,
    val connecting: CalendarSource? = null,
    val message: String? = null,
    val darkMode: Boolean = false,
    val settings: Settings = Settings(),
    val timetableImport: TimetableImportState = TimetableImportState.IDLE,
    val printCredit: PrintCredit? = null,
    val wiezen: WiezenGame = WiezenGame(),
    val runBest: Int = 0,
    /** The record of the 24-hour run, in tenths of a lap. */
    val runLaps: Int = 0,
    /** The best time on each ski slope, as the ski game writes it. */
    val skiTimes: String = "{}",
    /** The number of the figure that was last chosen for a game, or -1. */
    val character: Int = -1,
    val poepen: PoepenGame = PoepenGame(),
    /** The rules of Circle of Death that the student changed. */
    val circleRules: Map<Int, CircleRule> = emptyMap(),
    /** From KU Loket, also the ones that are over. */
    val loketExams: List<Exam> = emptyList(),
    val examImport: Boolean = false,
    /** From the calendars on the phone that the student chose. */
    val phone: List<CalendarEntry> = emptyList(),
    /** Added by the student. */
    val songs: List<Song> = emptyList(),
    /** A newer version of the app, or null when this is the newest. */
    val update: AppUpdate? = null,
) {
    /** The exams to come, soonest first. */
    val exams get() = (loketExams + personal.filter { it.exam }.map(Exam::of)).filter { it.over > now }.sortedBy { it.start }

    val today: LocalDate get() = now.toLocalDate()
    val upcoming get() = events.filter { it.effectiveEnd > now }
    val loggedIn get() = signUps != null
    /** A membership lasts one academic year. */
    val member get() = memberYear == academicYear(today) || memberConfirmed

    /** Their Industria account says so. */
    val memberConfirmed get() = loggedIn && accountYear == academicYear(today)
    val hasTimetable get() = CalendarSource.TIMETABLE in linked
}

/** The calendar year in which the academic year of [day] started. */
fun academicYear(day: LocalDate) = if (day.monthValue >= 9) day.year else day.year - 1

class AppModel(application: Application) : AndroidViewModel(application) {
    private val store = Store(application)
    private val web = Web()
    private val mutable = MutableStateFlow(
        AppState(
            events = store.events() ?: snapshotEvents,
            eventsUpdated = store.eventsUpdated,
            savedIds = store.savedIds,
            signUps = store.signUps,
            shifts = store.shifts,
            memberYear = store.memberYear,
            accountYear = store.accountYear,
            admin = store.admin,
            figure = store.figure,
            personal = store.personal,
            darkMode = store.darkMode,
            settings = store.settings,
            printCredit = store.printCredit,
            wiezen = store.wiezen,
            runBest = store.runBest,
            runLaps = store.runLaps,
            skiTimes = store.skiTimes,
            character = store.character,
            poepen = store.poepen,
            circleRules = store.circleRules,
            loketExams = store.exams,
            songs = store.songs,
            linked = CalendarSource.entries.filter { store.link(it) != null }.toSet(),
        ),
    )
    val state = mutable.asStateFlow()

    /** The screen that a widget asked for. */
    val start = MutableStateFlow<String?>(null)

    val pages = IndustriaPages(application.cacheDir)

    private var updateChecked: Instant? = null

    init {
        viewModelScope.launch { loadCalendars() }
        PlanSync.scheduleRefresh(application)
        ToledoNews.schedule(application, store.settings.toledoNews)
        viewModelScope.launch {
            // Everything that the widget and the reminders show.
            state.map { listOf(it.events, it.calendar, it.shifts, it.personal, it.savedIds, it.signUps, it.settings, it.darkMode, it.loketExams) }
                .distinctUntilChanged().collectLatest {
                    delay(500)
                    syncPlan()
                }
        }
    }

    fun refreshIfStale() {
        mutable.update { it.copy(now = LocalDateTime.now()) }
        loadPhone()
        val updated = store.eventsUpdated
        val version = getApplication<Application>().run { packageManager.getPackageInfo(packageName, 0).longVersionCode }
        // A new version of the app can show things that the old one didn't load.
        val newVersion = store.refreshedBy != version
        store.refreshedBy = version
        if (newVersion || updated == null || Duration.between(updated, Instant.now()) > Duration.ofHours(6)) {
            refresh(quiet = true)
        }
        checkForUpdate()
    }

    /** Older versions keep working, so nothing happens when this fails. */
    private fun checkForUpdate(now: Boolean = false) {
        if (!now && updateChecked?.let { Duration.between(it, Instant.now()) < Duration.ofHours(6) } == true) return
        viewModelScope.launch {
            attempt {
                val app = getApplication<Application>()
                val update = AppUpdate.check(app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode.toInt())
                updateChecked = Instant.now()
                mutable.update { it.copy(update = update) }
            }
        }
    }

    fun refresh(quiet: Boolean = false) {
        if (state.value.refreshing) return
        if (!quiet) checkForUpdate(now = true)
        mutable.update { it.copy(refreshing = true, now = LocalDateTime.now()) }
        viewModelScope.launch {
            val failures = mutableListOf<String>()
            attempt {
                val events = web.events(YearMonth.now())
                val at = Instant.now()
                withContext(Dispatchers.IO) { store.setEvents(events) }
                store.eventsUpdated = at
                mutable.update { it.copy(events = events, eventsUpdated = at) }
            }.onFailure { failures += t("activities", "activiteiten", "activités") }

            attempt { loadSignUps() }.onFailure { failures += t("sign-ups", "inschrijvingen", "inscriptions") }

            attempt { loadShifts() }.onFailure { failures += t("shifts", "shiften", "shifts") }

            for (source in state.value.linked) {
                val link = store.link(source) ?: continue
                attempt {
                    val ics = web.calendar(link)
                    withContext(Dispatchers.IO) { store.setFeed(source, ics) }
                }.onFailure { failures += source.label }
            }
            loadCalendars()
            mutable.update {
                it.copy(
                    refreshing = false,
                    message = if (failures.isEmpty() || quiet) it.message
                    else t("Couldn't refresh ${failures.joinToString(" and ")}. Showing the last version.", "Kon ${failures.joinToString(" en ")} niet vernieuwen. Je ziet de laatste versie.", "Actualisation impossible : ${failures.joinToString(" et ")}. Voici la dernière version."),
                )
            }
        }
    }

    /** Call after the student used Industria's pages, where they may have logged in, out or signed up. */
    fun accountPageClosed() {
        val wasLoggedIn = state.value.loggedIn
        viewModelScope.launch {
            attempt { loadSignUps() }.onFailure { show(t("Couldn't check your Industria account. Try again later.", "Kon je Industria-account niet nakijken. Probeer het later opnieuw.", "Impossible de vérifier ton compte Industria. Réessaie plus tard.")) }
            attempt { loadShifts() }.onFailure { show(t("Couldn't check your shifts. Try again later.", "Kon je shiften niet nakijken. Probeer het later opnieuw.", "Impossible de vérifier tes shifts. Réessaie plus tard.")) }
            if (!wasLoggedIn && state.value.loggedIn) show(t("You're logged in to Industria", "Je bent ingelogd bij Industria", "Tu es connecté à Industria"))
        }
    }

    fun logOut() {
        clearCookies(Web.ACCOUNT_SITE)
        setSignUps(null)
        setShifts(null)
        setAccount(null)
    }

    /** Removes everything the app keeps on the phone, also the logins. Android closes the app when it's done. */
    fun eraseEverything() {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            // The widget on the home screen would otherwise keep showing the old agenda.
            Store(app).erase()
            PlanSync.updateQuietly(app)
            app.getSystemService(NotificationManager::class.java).cancelAll()
            if (!app.getSystemService(ActivityManager::class.java).clearApplicationUserData()) {
                show(t("Couldn't erase everything. Remove the app to erase your data.", "Kon niet alles wissen. Verwijder de app om je gegevens te wissen.", "Impossible de tout effacer. Supprime l'appli pour effacer tes données."))
            }
        }
    }

    val crew = CrewSource({ web.openShifts(accountCookie()) }, { web.rewards(accountCookie()) })

    private fun accountCookie() = CookieManager.getInstance().getCookie(Web.ACCOUNT_SITE).orEmpty()

    private suspend fun loadSignUps() {
        val cookie = CookieManager.getInstance().getCookie(Web.ACCOUNT_SITE)
        setSignUps(if (cookie.isNullOrEmpty()) null else web.signUps(cookie))
    }

    private suspend fun loadShifts() {
        val cookie = CookieManager.getInstance().getCookie(Web.ACCOUNT_SITE)
        setShifts(if (cookie.isNullOrEmpty()) null else web.shifts(cookie))
        // Not worth a warning: without this, students can still say it themselves.
        attempt { setAccount(if (cookie.isNullOrEmpty()) null else web.account(cookie, academicYear(LocalDate.now()), ::figures)) }
    }

    private fun figures() = getApplication<Application>().assets.open(Figure.FILE).bufferedReader().use { it.readText() }

    private fun setAccount(account: Account?) {
        store.accountYear = account?.year ?: 0
        store.admin = account?.admin == true
        store.figure = account?.figure
        mutable.update { it.copy(accountYear = store.accountYear, admin = store.admin, figure = store.figure) }
    }

    private fun setShifts(shifts: MyShifts?) {
        store.shifts = shifts
        mutable.update { it.copy(shifts = shifts) }
    }

    private fun setSignUps(ids: Set<Int>?) {
        store.signUps = ids
        mutable.update { it.copy(signUps = ids) }
    }

    /** Looks up the timetable in KU Loket, unless there is one or the student removed it. */
    fun importTimetable() {
        if (state.value.hasTimetable || !store.autoTimetable) return
        mutable.update { it.copy(timetableImport = TimetableImportState.LOADING) }
    }

    /** [link] is empty when KU Loket has none, and null when KU Loket could not be read. */
    fun timetableFound(link: String?) {
        val result = when {
            link == null -> TimetableImportState.FAILED
            link.isEmpty() -> TimetableImportState.NO_LINK
            else -> TimetableImportState.IDLE
        }
        mutable.update { it.copy(timetableImport = result) }
        if (!link.isNullOrEmpty()) connect(CalendarSource.TIMETABLE, link)
    }

    /** Looks for the exams in KU Loket, at most twice a day unless [now]. */
    fun importExams(now: Boolean = false) {
        val checked = store.examsChecked
        if (!now && checked != null && Duration.between(checked, Instant.now()) < Duration.ofHours(12)) return
        mutable.update { it.copy(examImport = true) }
    }

    /** [exams] is null when KU Loket could not be read. Then the ones from last time stay. */
    fun examsFound(exams: List<Exam>?) {
        if (exams != null) {
            store.exams = exams
            store.examsChecked = Instant.now()
        }
        mutable.update { it.copy(examImport = false, loketExams = exams ?: it.loketExams) }
    }

    /** Reads the calendars on the phone again, which other apps can have changed. */
    private fun loadPhone() {
        viewModelScope.launch {
            val today = LocalDate.now()
            val entries = attempt {
                withContext(Dispatchers.IO) { PhoneCalendars.events(getApplication(), state.value.settings.phoneCalendars, today.minusDays(14), today.plusMonths(8)) }
            }.getOrDefault(emptyList())
            mutable.update { it.copy(phone = entries) }
        }
    }

    fun setSongs(songs: List<Song>) {
        store.songs = songs
        mutable.update { it.copy(songs = songs) }
    }

    fun setCircleRules(rules: Map<Int, CircleRule>) {
        store.circleRules = rules
        mutable.update { it.copy(circleRules = rules) }
    }

    fun setPoepen(game: PoepenGame) {
        store.poepen = game
        mutable.update { it.copy(poepen = game) }
    }

    /** What a game with the figures wants to remember, see FigureGame. */
    fun remember(event: String, value: String) {
        when (event) {
            "best" -> store.runBest = value.toInt()
            "laps" -> store.runLaps = value.toInt()
            "ski" -> store.skiTimes = value
            "who" -> store.character = value.toInt()
        }
        mutable.update { it.copy(runBest = store.runBest, runLaps = store.runLaps, skiTimes = store.skiTimes, character = store.character) }
    }

    fun setWiezen(game: WiezenGame) {
        store.wiezen = game
        mutable.update { it.copy(wiezen = game) }
    }

    fun printCreditFound(amount: String) {
        val credit = PrintCredit(amount, LocalDateTime.now())
        store.printCredit = credit
        mutable.update { it.copy(printCredit = credit) }
    }

    /** Also call when Toledo's deadlines changed, which this model doesn't hold. */
    suspend fun syncPlan() {
        withContext(Dispatchers.IO) {
            attempt { PlanSync.update(getApplication()) }
            attempt { InfoWidget.drawAll(getApplication()) }
            attempt { WidgetJob.schedule(getApplication(), all = false) }
        }
    }

    fun changeSettings(settings: Settings) {
        val calendars = state.value.settings.phoneCalendars != settings.phoneCalendars
        store.settings = settings
        Lang.use(settings.language)
        mutable.update { it.copy(settings = settings) }
        if (calendars) loadPhone()
        ToledoNews.schedule(getApplication(), settings.toledoNews)
        // The restaurant, the library or the language can be another one.
        WidgetJob.schedule(getApplication(), all = true)
    }

    fun toggleDarkMode() {
        store.darkMode = !state.value.darkMode
        mutable.update { it.copy(darkMode = store.darkMode) }
    }

    fun setMember(member: Boolean) {
        store.memberYear = if (member) academicYear(LocalDate.now()) else 0
        mutable.update { it.copy(memberYear = store.memberYear) }
    }

    fun savePersonal(item: PersonalItem) = setPersonal(state.value.personal.filter { it.id != item.id } + item)

    fun deletePersonal(id: Long) = setPersonal(state.value.personal.filter { it.id != id })

    private fun setPersonal(items: List<PersonalItem>) {
        store.personal = items
        mutable.update { it.copy(personal = items) }
    }

    fun toggleSaved(id: Int) {
        val saved = state.value.savedIds.let { if (id in it) it - id else it + id }
        store.savedIds = saved
        mutable.update { it.copy(savedIds = saved) }
    }

    fun connect(source: CalendarSource, input: String) {
        val link = Web.normaliseLink(input)
        if (link == null) {
            show(t("That doesn't look like a calendar link. It should start with https://", "Dat lijkt geen agendalink. Een link begint met https://", "Ça ne ressemble pas à un lien d'agenda. Il doit commencer par https://"))
            return
        }
        mutable.update { it.copy(connecting = source) }
        viewModelScope.launch {
            attempt {
                val ics = web.calendar(link)
                parse(source, ics)
                withContext(Dispatchers.IO) { store.setFeed(source, ics) }
                store.setLink(source, link)
                store.autoTimetable = true
                mutable.update { it.copy(linked = it.linked + source) }
                loadCalendars()
            }.onSuccess { show(t("Your ${source.label} is connected", "Je ${source.label} is gekoppeld", "Connecté : ${source.label}")) }
                .onFailure { show(t("Couldn't read a calendar from that link. Check that you copied all of it.", "Kon geen agenda lezen via die link. Kijk na of je de hele link hebt gekopieerd.", "Impossible de lire un agenda avec ce lien. Vérifie que tu l'as copié en entier.")) }
            mutable.update { it.copy(connecting = null) }
        }
    }

    fun disconnect(source: CalendarSource) {
        store.autoTimetable = false
        store.setLink(source, null)
        mutable.update { s ->
            s.copy(linked = s.linked - source, calendar = s.calendar.filterNot { it.source == source })
        }
    }

    fun messageShown() = mutable.update { it.copy(message = null) }

    fun show(message: String) = mutable.update { it.copy(message = message) }

    private suspend fun loadCalendars() {
        val entries = withContext(Dispatchers.IO) {
            CalendarSource.entries.flatMap { source ->
                store.feed(source)?.let { ics -> attempt { parse(source, ics) }.getOrNull() }.orEmpty()
            }.sortedBy { it.start }
        }
        mutable.update { it.copy(calendar = entries) }
    }

    private suspend fun parse(source: CalendarSource, ics: String) = withContext(Dispatchers.Default) {
        val today = LocalDate.now()
        CalendarParser.parse(ics, source, today.minusDays(14), today.plusMonths(8))
    }

    /** runCatching that lets coroutine cancellation through. */
    private inline fun <T> attempt(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

val CalendarSource.label
    get() = when (this) {
        CalendarSource.TIMETABLE -> t("timetable", "lessenrooster", "horaire")
        CalendarSource.TOLEDO -> t("Toledo calendar", "Toledo-agenda", "agenda Toledo")
        CalendarSource.PHONE -> t("phone calendar", "telefoonagenda", "agenda du téléphone")
    }
