package be.industriaapp.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import be.industriaapp.AppModel
import be.industriaapp.AppState
import be.industriaapp.StartPage
import be.industriaapp.TimetableImportState
import be.industriaapp.ToledoModel
import be.industriaapp.ToledoState
import be.industriaapp.NoteExport
import be.industriaapp.NotesActivity
import be.industriaapp.VideoActivity
import be.industriaapp.data.Archive
import be.industriaapp.data.Attachment
import be.industriaapp.data.CalendarSource
import be.industriaapp.data.Course
import be.industriaapp.data.IndustriaEvent
import be.industriaapp.data.IndustriaPage
import be.industriaapp.data.KuLoket
import be.industriaapp.data.IsVideo
import be.industriaapp.data.Kept
import be.industriaapp.data.NotKept
import be.industriaapp.data.NotSignedIn
import be.industriaapp.data.Notes
import be.industriaapp.data.PersonalItem
import be.industriaapp.data.Recup
import be.industriaapp.data.RecupList
import be.industriaapp.data.Settings
import be.industriaapp.data.Figure
import be.industriaapp.data.Findable
import be.industriaapp.data.CircleRule
import be.industriaapp.data.PoepenGame
import be.industriaapp.data.Song
import be.industriaapp.data.Songs
import be.industriaapp.data.WiezenGame
import be.industriaapp.data.Toledo
import be.industriaapp.t
import be.industriaapp.ImportActivity
import be.industriaapp.data.Note
import java.io.IOException
import java.io.File
import java.time.LocalDateTime
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject

enum class Tab(private val text: () -> String, val icon: ImageVector) {
    HOME({ "Home" }, Icons.Rounded.Home),
    TOLEDO({ "Toledo" }, Icons.Rounded.School),
    AGENDA({ "Agenda" }, Icons.Rounded.CalendarMonth),
    EVENTS({ "Events" }, Icons.Rounded.Celebration),
    GAMES({ t("Games", "Spellen", "Jeux") }, Icons.Rounded.Casino),
    INDUSTRIA({ "Industria" }, Icons.Rounded.Groups);

    val label get() = text()
}

/** What the screens can ask for. */
class UiActions(
    val open: (String) -> Unit,
    val email: (String) -> Unit,
    val dial: (String) -> Unit,
    val map: (String) -> Unit,
    val share: (IndustriaEvent) -> Unit,
    val addToCalendar: (IndustriaEvent) -> Unit,
    val toggleSaved: (Int) -> Unit,
    val toggleDarkMode: () -> Unit,
    val changeSettings: (Settings) -> Unit,
    val setMember: (Boolean) -> Unit,
    val eraseEverything: () -> Unit,
    val savePersonal: (PersonalItem) -> Unit,
    val deletePersonal: (Long) -> Unit,
    val setWiezen: (WiezenGame) -> Unit,
    val setPoepen: (PoepenGame) -> Unit,
    val setCircleRules: (Map<Int, CircleRule>) -> Unit,
    val rememberGame: (event: String, value: String) -> Unit,
    val setSongs: (List<Song>) -> Unit,
    val refresh: () -> Unit,
    val connect: (CalendarSource, String) -> Unit,
    val disconnect: (CalendarSource) -> Unit,
    val logOut: () -> Unit,
    val refreshToledo: () -> Unit,
    val logOutToledo: () -> Unit,
    /** A link in a text: a Toledo file is downloaded, anything else is opened. */
    val openLink: (String) -> Unit,
    /** The same for a link in a course, so that notes on the file end up with that course. */
    val openCourseLink: (course: String, url: String) -> Unit,
    val openFile: (courseId: String, contentId: String, file: Attachment) -> Unit,
    val play: (url: String, name: String) -> Unit,
    val deleteOldCourse: (Course) -> Unit, val saveCourse: (Course) -> Unit,
    /** How many bytes the files from Toledo take. */
    val usedSpace: suspend () -> Long,
    val openedToledo: () -> Unit = {},
    /** Asks KU Loket for the exams again. */
    val findExams: () -> Unit = {},
    /** Only where the student can write. */
    val notes: NoteActions? = null,
)

@Composable
fun IndustriaRoot(model: AppModel, toledo: ToledoModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val start by model.start.collectAsStateWithLifecycle()
    val toledoState by toledo.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableStateOf<String?>(null) }

    // The page inside the app covers the message bar, so these messages use the system's own.
    fun tell(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    // The student chose something in the player.
    var fromPlayer by remember { mutableStateOf<ActivityResult?>(null) }
    val player = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { fromPlayer = it }
    var importFor by rememberSaveable { mutableStateOf<String?>(null) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files ->
        if (files.isNotEmpty()) scope.launch { model.show(ImportActivity.message(NotesActivity.import(context.applicationContext, files, importFor).size, files.size)) }
    }
    // The zip with notes that waits for a place, and what isn't in it.
    var zip by rememberSaveable { mutableStateOf<String?>(null) }
    var zipMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val zipSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { place ->
        val file = zip?.let(::File)
        if (place != null && file != null) scope.launch {
            val saved = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(place, "wt")!!.use { out -> file.inputStream().use { it.copyTo(out) } } }.isSuccess }
            model.show(listOfNotNull(if (saved) t("Saved ${file.name}", "${file.name} is opgeslagen", "${file.name} est enregistré") else t("Couldn't save the zip", "Kon de zip niet opslaan", "Impossible d'enregistrer le zip"), zipMessage).joinToString("\n"))
        }
    }
    var zipping by remember { mutableStateOf(false) }
    fun exportNotes(course: String?, share: Boolean) {
        if (zipping) return
        zipping = true
        tell(t("Making the zip…", "Zip maken…", "Création du zip…"))
        scope.launch {
            try {
                val result = NoteExport.zip(context.applicationContext, NotesActivity.notes(context), course)
                zipMessage = NoteExport.message(result)
                if (share) {
                    zipMessage?.let(model::show)
                    Actions.shareZip(context, result.zip)
                } else {
                    zip = result.zip.path
                    zipSaver.launch(result.zip.name)
                }
            } catch (_: IOException) {
                model.show(t("Couldn't make the zip. Is your tablet full?", "Kon de zip niet maken. Is je tablet vol?", "Impossible de créer le zip. Ta tablette est-elle pleine ?"))
            } finally {
                zipping = false
            }
        }
    }
    LaunchedEffect(Unit) { ImportActivity.offer(context) }
    fun play(url: String, name: String) = player.launch(VideoActivity.intent(context, url, name))
    fun logIn(url: String) {
        tell(t("Log in and open the file again", "Log in en open het bestand opnieuw", "Connecte-toi et rouvre le fichier"))
        page = if (Archive.isFile(url)) Archive.LOGIN else Toledo.LOGIN
    }
    fun courseName(id: String) = toledo.state.value.every.find { it.id == id }?.name
    fun download(url: String, name: String?, whole: Boolean = false, course: String? = null) {
        if (!whole && name != null && Kept.isVideo(name)) return play(url, name)
        tell(
            if (name != null && Toledo.isSlides(name)) t("Opening $name as a PDF…", "$name openen als pdf…", "Ouverture de $name en PDF…")
            else t("Opening ${name ?: "file"}…", "${name ?: "Bestand"} openen…", "Ouverture de ${name ?: "file"}…"),
        )
        scope.launch {
            val old = toledo.state.value.run { courses.none { it.name == course } && old.any { it.name == course } }
            val opened = try {
                toledo.download(url, name, whole, old).let { file ->
                    if (file.extension.lowercase() == "pdf" && NotesActivity.fits(context) && NotesActivity.opens(file)) {
                        context.startActivity(NotesActivity.intent(context, Notes.idOf(url), file.name.removeSuffix(".pdf"), course, file))
                        true
                    } else {
                        if (Toledo.isSlides(file.name)) tell(t("There's no PDF of this, so it opens as a PowerPoint", "Hier is geen pdf van, dus het opent als PowerPoint", "Il n'y a pas de PDF, donc il s'ouvre comme PowerPoint"))
                        Actions.file(context, file)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IsVideo) {
                play(url, e.name)
                true
            } catch (_: NotSignedIn) {
                logIn(url)
                true
            } catch (_: NotKept) {
                tell(t("${name ?: "This file"} wasn't saved on your phone", "${name ?: "Dit bestand"} is niet op je telefoon bewaard", "${name ?: "Ce fichier"} n'a pas été enregistré sur ton téléphone"))
                true
            } catch (_: Exception) {
                tell(t("Couldn't download ${name ?: "this file"}", "Kon ${name ?: "dit bestand"} niet downloaden", "Impossible de télécharger ${name ?: "this file"}"))
                true
            }
            if (!opened) tell(t("No app on this phone can open this file", "Geen app op deze telefoon kan dit bestand openen", "Aucune appli sur ce téléphone ne peut ouvrir ce fichier"))
        }
    }
    LaunchedEffect(fromPlayer) {
        val url = fromPlayer?.data?.getStringExtra(VideoActivity.URL) ?: return@LaunchedEffect
        when (fromPlayer?.resultCode) {
            VideoActivity.DOWNLOAD -> download(url, fromPlayer?.data?.getStringExtra(VideoActivity.NAME), whole = true)
            VideoActivity.LOGIN -> logIn(url)
        }
        fromPlayer = null
    }
    val actions = remember(model, toledo, context) {
        fun check(opened: Boolean) {
            if (!opened) model.show(t("No app on this phone can open that", "Geen app op deze telefoon kan dat openen", "Aucune appli sur ce téléphone ne peut ouvrir ça"))
        }
        fun open(url: String) {
            when {
                url == Links.AUTHENTICATOR && openApp(context, AUTHENTICATOR) -> Unit
                url == Links.MAIL && openApp(context, "com.microsoft.office.outlook") -> Unit
                opensInApp(url) -> page = url
                else -> check(Actions.web(context, url))
            }
        }
        fun link(url: String, course: String?) {
            when {
                isToledoFile(url) -> download(url, null, course = course)
                Archive.recording(url) != null -> play(url, t("Lesson recording", "Lesopname", "Enregistrement de cours"))
                // The page inside the app cannot show these.
                url.endsWith(".pdf") && url.startsWith("https://") -> check(Actions.web(context, url))
                url.startsWith("https://") || url.startsWith("http://") -> open(url)
                url.startsWith("mailto:") -> check(Actions.email(context, url.removePrefix("mailto:").substringBefore('?')))
                url.startsWith("tel:") -> check(Actions.dial(context, url.removePrefix("tel:")))
            }
        }
        UiActions(
            open = ::open,
            email = { check(Actions.email(context, it)) },
            dial = { check(Actions.dial(context, it)) },
            map = { check(Actions.map(context, it)) },
            share = { check(Actions.share(context, it)) },
            addToCalendar = { check(Actions.addToCalendar(context, it)) },
            toggleSaved = model::toggleSaved,
            toggleDarkMode = model::toggleDarkMode,
            changeSettings = model::changeSettings,
            setMember = model::setMember,
            eraseEverything = model::eraseEverything,
            savePersonal = model::savePersonal,
            deletePersonal = model::deletePersonal,
            setWiezen = model::setWiezen,
            setPoepen = model::setPoepen,
            setCircleRules = model::setCircleRules,
            rememberGame = model::remember,
            setSongs = model::setSongs,
            refresh = { model.refresh() },
            connect = model::connect,
            disconnect = model::disconnect,
            logOut = model::logOut,
            refreshToledo = toledo::refresh,
            logOutToledo = toledo::logOut,
            openLink = { link(it, null) },
            openCourseLink = { course, url -> link(url, course) },
            openFile = { course, content, file -> download(if (Archive.has(course)) file.id else toledo.api.attachmentUrl(course, content, file.id), file.name, course = courseName(course)) },
            play = ::play,
            deleteOldCourse = toledo::deleteOld,
            saveCourse = { course -> toledo.save(course) { model.show(it) } },
            usedSpace = toledo::usedSpace,
            openedToledo = toledo::checkToledo,
            findExams = { model.importExams(now = true) },
            notes = if (!NotesActivity.fits(context)) null else NotesActivity.notes(context).let { notes ->
                NoteActions(
                    all = { withContext(Dispatchers.IO) { notes.all() } },
                    open = { context.startActivity(NotesActivity.intent(context, it.id, it.title, it.course)) },
                    new = { course -> 
                        // Without a course, the class that is on now says what the note is about.
                        val now = LocalDateTime.now()
                        val lesson = if (course != null) null else model.state.value.calendar.find { it.source == CalendarSource.TIMETABLE && it.start.minusMinutes(10) <= now && now < it.end }?.title
                        scope.launch {
                            val taken = withContext(Dispatchers.IO) { notes.all().map { it.title }.toSet() }
                            val place = course ?: lesson?.takeIf { name -> toledo.state.value.courses.any { it.name == name } }
                            context.startActivity(NotesActivity.intent(context, Notes.newId(), Note.title(course ?: lesson, LocalDate.now().short(), taken), place, auto = true))
                        }
                    },
                    import = { course -> importFor = course; importer.launch(arrayOf("application/pdf")) },
                    rename = { note, title -> scope.launch(Dispatchers.IO) { notes.rename(note.id, title) } },
                    courses = { toledo.state.value.every.map { it.name }.distinct().sorted() },
                    move = { note, course -> scope.launch(Dispatchers.IO) { notes.move(note.id, course) } },
                    delete = { note -> scope.launch(Dispatchers.IO) { notes.delete(note.id) } },
                    export = ::exportNotes,
                )
            },
        )
    }
    val source = remember(toledo) {
        object : CourseSource {
            private fun isOld(id: String) = toledo.state.value.old.any { it.id == id }

            override suspend fun contents(courseId: String, folder: String?) = if (Archive.has(courseId)) toledo.archive.contents(courseId, folder) else toledo.read(isOld(courseId)) { contents(courseId, folder) }
            override suspend fun attachments(courseId: String, contentId: String) = if (Archive.has(courseId)) toledo.archive.attachments(courseId, contentId) else toledo.read(isOld(courseId)) { attachments(courseId, contentId) }
            override suspend fun recordings(courseId: String) = if (isOld(courseId)) toledo.gallery.saved(courseId) else toledo.gallery.recordings(courseId)
            override suspend fun announcements(course: Course) = toledo.read(isOld(course.id)) { announcements(course) }
            override suspend fun grades(courseId: String) =
                (toledo.state.value.userId ?: throw NotSignedIn()).let { toledo.read(isOld(courseId)) { grades(courseId, it) } }
        }
    }

    // Toledo's deadlines join the agenda.
    val combined = remember(state, toledoState.calendar) {
        state.copy(calendar = (state.calendar.filter { it.source != CalendarSource.TOLEDO } + toledoState.calendar).sortedBy { it.start })
    }
    val colors = remember(toledoState.courses, toledoState.portal, state.calendar) {
        CourseColors(toledoState.courses.ifEmpty { toledoState.archived }.ifEmpty { toledoState.portal?.courses.orEmpty() }.sortedBy { it.id }.map { it.name }, state.calendar.filter { !it.allDay }.map { it.title })
    }
    CompositionLocalProvider(LocalCourseColors provides colors) {
        IndustriaScaffold(combined, toledoState, source, actions, model.pages::page, RecupList::recent, model::messageShown, start = start, crew = model.crew, onStarted = { model.start.value = null })
    }

    LaunchedEffect(toledoState.calendar) { model.syncPlan() }
    LaunchedEffect(toledoState.signedIn) {
        if (toledoState.signedIn) {
            model.importTimetable()
            model.importExams()
        }
    }
    if (state.timetableImport == TimetableImportState.LOADING) TimetableImport(model::timetableFound)
    else if (state.examImport) ExamImport(model::examsFound)
    else if (toledoState.portalLogin && page == null && (toledoState.signedIn || toledoState.down)) PortalImport(toledo::portalLoginDone)
    LaunchedEffect(state.settings.toledoSave, state.settings.toledoSaveMobile, state.settings.toledoSaveVideos, state.settings.toledoSpace) { toledo.saveSettingsChanged() }
    page?.let { url ->
        // A dialog, so that it also covers an open activity sheet.
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            InAppWeb(
                url, onDownload = { address, name -> download(address, name, course = Regex("""/courses/(_\d+_\d+)|course_id=(_\d+_\d+)""").find(url)?.run { groupValues.drop(1).first { it.isNotEmpty() } }?.let(::courseName)) },
                onTimetable = { page = null; model.timetableFound(it) },
                onPrintCredit = model::printCreditFound,
                onExams = {
                    page = null
                    model.examsFound(it)
                    tell(if (it.isEmpty()) t("KU Loket has no exams for you yet", "KU Loket heeft nog geen examens voor jou", "KU Loket n'a pas encore d'examens pour toi") else t("Exams found: ${it.size}", "Examens gevonden: ${it.size}", "Examens trouvés : ${it.size}"))
                },
            ) {
                page = null
                if ("kuleuven" in url) toledo.refresh() else model.accountPageClosed()
                if (url == KuLoket.AGENDA_SYNC) model.importTimetable()
            }
        }
    }
}

@Composable
fun IndustriaScaffold(
    state: AppState,
    toledo: ToledoState,
    source: CourseSource,
    actions: UiActions,
    industriaPages: suspend (String) -> IndustriaPage,
    recup: suspend (LocalDate) -> Recup,
    onMessageShown: () -> Unit = {},
    startTab: Tab = Tab.HOME,
    start: String? = null,
    onStarted: () -> Unit = {},
    crew: CrewSource = CrewSource({ emptyList() }, { emptyList() }),
) {
    if (!state.settings.toured) {
        TourScreen(state, toledo.signedIn, actions)
        return
    }
    var tab by rememberSaveable { mutableStateOf(startTab) }
    LaunchedEffect(tab) { if (tab == Tab.TOLEDO) actions.openedToledo() }
    var openEvent by rememberSaveable { mutableStateOf<Int?>(null) }
    // The own agenda item that is being changed, or the day to add one on.
    var openPersonal by rememberSaveable { mutableStateOf<Long?>(null) }
    var addOn by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var addExam by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var agendaDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    // Inside the Toledo tab: a course id, ALMA, LIBRARIES, PRINT, EXAMS, NOTES, or null for the overview.
    // The tab with old courses is still open after going back from one.
    var showOld by rememberSaveable { mutableStateOf(false) }
    var toledoPage by rememberSaveable { mutableStateOf<String?>(null) }
    var game by rememberSaveable { mutableStateOf<String?>(null) }
    val games = remember { GamesState() }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var agendaSettings by rememberSaveable { mutableStateOf(false) }
    var industriaPath by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // Home opened the page in the Industria tab, so going back returns there.
    var fromHome by rememberSaveable { mutableStateOf(false) }
    val home = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(start) {
        if (start == null) return@LaunchedEffect
        settingsOpen = false
        searching = false
        openEvent = null
        fromHome = false
        when (start) {
            StartPage.ALMA, StartPage.LIBRARIES, StartPage.PRINT, StartPage.TOLEDO -> {
                toledoPage = when (start) {
                    StartPage.ALMA -> ALMA
                    StartPage.LIBRARIES -> LIBRARIES
                    StartPage.PRINT -> PRINT
                    else -> null
                }
                tab = Tab.TOLEDO
            }
            StartPage.RECUP, StartPage.MAGAZINE -> {
                industriaPath = listOf(if (start == StartPage.RECUP) RECUP else MAGAZINE)
                tab = Tab.INDUSTRIA
            }
            StartPage.AGENDA -> tab = Tab.AGENDA
            else -> {
                openEvent = start.removePrefix(StartPage.EVENT).toIntOrNull()
                tab = Tab.EVENTS
            }
        }
        onStarted()
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }
    BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            // Six labels only fit side by side up to a point, so very large text is capped here.
            val density = LocalDensity.current
            val labelDensity = Density(density.density, density.fontScale.coerceAtMost(1.1f))
            NavigationBar {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it,
                        onClick = {
                            // Tapping the open tab again returns to its first screen.
                            if (it == Tab.TOLEDO && tab == it) toledoPage = null
                            if (it == Tab.GAMES && tab == it) game = null
                            if (it == Tab.HOME) {
                                settingsOpen = false
                                searching = false
                            }
                            if (it == Tab.AGENDA) agendaSettings = false
                            if (it == Tab.INDUSTRIA && tab == it) industriaPath = emptyList()
                            fromHome = false
                            tab = it
                        },
                        icon = { Icon(it.icon, contentDescription = null) },
                        label = { CompositionLocalProvider(LocalDensity provides labelDensity) { Text(it.label, maxLines = 1) } },
                    )
                }
            }
        },
    ) { padding ->
        Crossfade(tab, Modifier.fillMaxSize().padding(padding), label = "tab") { current ->
            when (current) {
                Tab.HOME -> if (settingsOpen) SettingsScreen(state, actions, onBack = { settingsOpen = false }) else if (searching) {
                    val context = LocalContext.current
                    val songs = remember { Songs.shipped(context) }
                    val all = findables(
                        state, toledo, songs, actions, onEvent = { openEvent = it }, onPersonal = { openPersonal = it }, onTab = { tab = it },
                        onDay = { agendaDay = it; agendaSettings = false; tab = Tab.AGENDA }, onToledo = { toledoPage = it; tab = Tab.TOLEDO }, onGame = { game = it; tab = Tab.GAMES },
                        onIndustria = { industriaPath = listOf(it); fromHome = true; tab = Tab.INDUSTRIA }, onSettings = { settingsOpen = true },
                    )
                    SearchScreen(all) { searching = false }
                } else HomeScreen(
                    state, actions, onSearch = { searching = true }, onExams = { toledoPage = EXAMS; tab = Tab.TOLEDO }, onSettings = { settingsOpen = true }, onEvent = { openEvent = it }, onTab = { tab = it },
                    onAlma = { toledoPage = ALMA; tab = Tab.TOLEDO }, onPersonal = { openPersonal = it },
                    list = home,
                    onIndustria = { industriaPath = listOf(it); fromHome = true; tab = Tab.INDUSTRIA }, pages = industriaPages, recup = recup,
                )
                Tab.EVENTS -> EventsScreen(state, actions, onEvent = { openEvent = it })
                Tab.AGENDA -> if (agendaSettings) SettingsScreen(state, actions, agendaOnly = true) { agendaSettings = false } else AgendaScreen(
                    state, onEvent = { openEvent = it }, onPersonal = { openPersonal = it },
                    onShift = { actions.open(Links.MY_SHIFTS) }, onRoom = actions.open, onAdd = { addOn = it },
                    onConnect = { tab = Tab.TOLEDO }, onSettings = { agendaSettings = true }, show = agendaDay, onShown = { agendaDay = null },
                )
                Tab.TOLEDO -> {
                    val course = toledo.every.find { it.id == toledoPage }
                    when {
                        toledoPage == ALMA -> AlmaScreen(state.today, state.settings, actions.changeSettings, onBack = { toledoPage = null })
                        toledoPage == LIBRARIES -> LibrariesScreen(state, actions, onBack = { toledoPage = null })
                        toledoPage == PRINT -> PrintScreen(state, actions, onBack = { toledoPage = null })
                        toledoPage == EXAMS -> ExamsScreen(state, actions, onPersonal = { openPersonal = it }, onAdd = { addExam = true }, onBack = { toledoPage = null })
                        toledoPage == NOTES && actions.notes != null -> NotesScreen(actions.notes, onBack = { toledoPage = null })
                        toledoPage?.startsWith(OLD_NOTES) == true && actions.notes != null -> NotesScreen(actions.notes, toledoPage!!.removePrefix(OLD_NOTES), onBack = { toledoPage = null })
                        course != null -> key(course.id) { CourseScreen(course, source, actions, toledo.keptAt.takeIf { toledo.offline }, toledo.saving, course in toledo.old, onBack = { toledoPage = null }) }
                        else -> ToledoScreen(state, toledo, actions, onCourse = { toledoPage = it }, onAlma = { toledoPage = ALMA }, onLibraries = { toledoPage = LIBRARIES }, onPrint = { toledoPage = PRINT }, onExams = { toledoPage = EXAMS }, onNotes = { toledoPage = NOTES }, showOld, { showOld = it })
                    }
                }
                Tab.GAMES -> GamesScreen(state.circleRules, actions.setCircleRules, state.wiezen, actions.setWiezen, state.poepen, actions.setPoepen, game, games, state.figureGames(actions)) { game = it }
                Tab.INDUSTRIA -> AssociationScreen(
                    state, actions, industriaPages, crew, industriaPath, onEvent = { openEvent = it }, onRun = { game = RUN; tab = Tab.GAMES },
                    onPath = {
                        if (it.isEmpty() && fromHome) tab = Tab.HOME
                        industriaPath = it
                    },
                )
            }
        }
    }

    state.events.find { it.id == openEvent }?.let {
        EventSheet(it, state, actions, onDismiss = { openEvent = null })
    }
    addOn?.let { PersonalItemSheet(null, it, actions, onDismiss = { addOn = null }) }
    if (addExam) PersonalItemSheet(null, state.today, actions, onDismiss = { addExam = false }, asExam = true)
    state.personal.find { it.id == openPersonal }?.let {
        PersonalItemSheet(it, it.start.toLocalDate(), actions, onDismiss = { openPersonal = null })
    }
}

/** The games with the figures. A praesidium member who is logged in plays with their own one, unless they choose another. */
internal fun AppState.figureGames(actions: UiActions): Map<String, FigureGame> {
    val look = figure?.takeIf { loggedIn }
    return mapOf(
        RUN to FigureGame(RUN_NAME, Figure.VIEWER, "play", look, mapOf("who" to character, "best" to runBest, "bestLaps" to runLaps), darkMode, actions.rememberGame),
        SKI to FigureGame(SKI_NAME, Figure.SKI, "ski", look, mapOf("who" to character, "times" to JSONObject(skiTimes)), darkMode, actions.rememberGame),
    )
}

/** Everything that the search on Home can find. */
private fun findables(
    state: AppState, toledo: ToledoState, songs: List<Song>, actions: UiActions, onEvent: (Int) -> Unit, onPersonal: (Long) -> Unit, onTab: (Tab) -> Unit,
    onDay: (LocalDate) -> Unit, onToledo: (String) -> Unit, onGame: (String) -> Unit, onIndustria: (String) -> Unit, onSettings: () -> Unit,
): List<Findable> {
    val industria = "Industria"
    val screens = listOf(
        Findable(t("Alma menu", "Alma-menu", "Menu Alma"), "Toledo", "eten lunch restaurant food manger") { onToledo(ALMA) },
        Findable(t("Libraries", "Bibliotheken", "Bibliothèques"), "Toledo", "bib agora library kurt plaats seat place studeren study") { onToledo(LIBRARIES) },
        Findable(t("Print", "Printen", "Imprimer"), "Toledo", "printer afdrukken kopie copy scan") { onToledo(PRINT) },
        Findable(t("Exams", "Examens", "Examens"), "Toledo", "ku loket") { onToledo(EXAMS) },
        Findable("Agenda", t("Classes, activities and your own items", "Lessen, activiteiten en je eigen items", "Cours, activités et tes éléments"), "lessenrooster timetable horaire kalender calendar") { onTab(Tab.AGENDA) },
        Findable("Events", industria, "activiteiten activités activities") { onTab(Tab.EVENTS) },
        Findable(t("Free shifts", "Vrije shiften", "Shifts libres"), industria, "crew shift helpen vrijwilliger volunteer bénévole punten points") { onIndustria(SHIFTS) },
        Findable(t("Rewards", "Beloningen", "Récompenses"), industria, "crewpunten crew points jeton") { onIndustria(REWARDS) },
        Findable(t("Settings", "Instellingen", "Réglages"), t("Language, reminders and Home", "Taal, herinneringen en startscherm", "Langue, rappels et accueil"), "widget melding notification google") { onSettings() },
        Findable("Mail", "KU Leuven", "outlook e-mail") { actions.open(Links.MAIL) },
        Findable("KU Loket", "KU Leuven") { actions.open(Links.KU_LOKET) },
    )
    val notes = if (actions.notes == null) emptyList() else listOf(Findable(NOTES_NAME, "Toledo", "notities schrijven pen notes cahier write") { onToledo(NOTES) })
    val games = listOf(
        PICKER to t("Finger picker", "Vingerkiezer", "Doigt au hasard"), WIEZEN to "Wiezen", POEPEN to t("Oh Hell", "Boerenbridge", "L'ascenseur"), MEXICO to "Mexico",
        BOMB to t("Ticking bomb", "Tikkende bom", "Bombe à retardement"), UNDERCOVER to "Undercover", PIMPAMPET to PIMPAMPET_NAME, CIRCLE to CIRCLE_NAME,
        FOUR to t("Four in a row", "Vier op een rij", "Puissance 4"), CHESS to t("Chess", "Schaken", "Échecs"), RUN to RUN_NAME, SKI to SKI_NAME,
    ).map { (page, name) -> Findable(name, Tab.GAMES.label, "spelletjes games jeux dobbelstenen kaarten bordspel 4 op een rij schaak" + when (page) { POEPEN -> " poepen"; PIMPAMPET -> " pim pam pet letter woord"; CIRCLE -> " kings kingsen ring of fire drankspel"; SKI -> " ski skiën skier pistes sneeuw"; else -> "" }) { onGame(page) } }
    val exams = state.exams.map { Findable(it.title, t("Exam", "Examen", "Examen") + ", " + it.day.relative(state.today), it.location.orEmpty()) { onDay(it.day) } }
    val events = state.upcoming.map { Findable(it.title, listOfNotNull(it.dateText(), it.location).joinToString(", "), "$industria ${it.description}") { onEvent(it.id) } }
    val courses = (toledo.courses.ifEmpty { toledo.archived } + toledo.old).map { Findable(it.name, "Toledo", it.code) { onToledo(it.id) } }
    val news = toledo.news.map { item -> Findable(item.title, item.course) { toledo.courses.find { it.name == item.course }?.let { onToledo(it.id) } ?: onTab(Tab.TOLEDO) } }
    val updates = toledo.updates.map { Findable(it.title, it.course) { toledo.course(it)?.let { course -> onToledo(course.id) } ?: onTab(Tab.TOLEDO) } }
    // Every class once, on its next day.
    val entries = (state.calendar + state.phone).filter { it.end > state.now }.sortedBy { it.start }.distinctBy { it.title to it.source }
        .map { Findable(it.title, listOfNotNull(it.start.toLocalDate().relative(state.today), it.location).joinToString(", ")) { onDay(it.start.toLocalDate()) } }
    val shifts = state.shifts?.shifts.orEmpty().filter { it.start > state.now }
        .map { Findable(it.title, t("Your shift", "Jouw shift", "Ton shift") + ", " + it.start.toLocalDate().relative(state.today)) { onDay(it.start.toLocalDate()) } }
    val personal = state.personal.filter { !it.exam }.map { Findable(it.title, t("Personal", "Persoonlijk", "Personnel"), it.location.orEmpty()) { onPersonal(it.id) } }
    val lyrics = (songs + state.songs).map { Findable(it.title, t("Songbook", "Liederboek", "Chansonnier"), it.text) { onIndustria(SONG + it.title) } }
    return screens + notes + games + exams + courses + events + shifts + entries + personal + associationPages(onIndustria, actions.open) + news + updates + lyrics
}

private const val ALMA = "alma"
private const val LIBRARIES = "libraries"
private const val PRINT = "print"
private const val EXAMS = "exams"
private const val NOTES = "notes"

/** Before the name of a course that the phone only has notes of. */
const val OLD_NOTES = "notes of "
