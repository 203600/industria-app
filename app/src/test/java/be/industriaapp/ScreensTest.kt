package be.industriaapp

import be.industriaapp.ui.TeacherContent
import be.industriaapp.ui.teacherBlocks
import be.industriaapp.ui.WordsKind
import be.industriaapp.ui.TeacherBlock
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.center
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import be.industriaapp.data.AlbumPart
import be.industriaapp.data.AlmaDay
import be.industriaapp.data.Announcement
import be.industriaapp.data.Attachment
import be.industriaapp.data.CalendarEntry
import be.industriaapp.data.CalendarSource
import be.industriaapp.data.ContentItem
import be.industriaapp.data.ContentKind
import be.industriaapp.data.Course
import be.industriaapp.data.Dish
import be.industriaapp.data.Grade
import be.industriaapp.data.HomeSection
import be.industriaapp.data.IndustriaPages
import be.industriaapp.data.Libraries
import be.industriaapp.data.PersonalItem
import be.industriaapp.data.Photo
import be.industriaapp.data.PlanKind
import be.industriaapp.data.Recup
import be.industriaapp.data.RecupContact
import be.industriaapp.data.RecupList
import be.industriaapp.data.RecupPrice
import be.industriaapp.data.RecupPriceGroup
import be.industriaapp.data.Settings
import be.industriaapp.data.OpenShift
import be.industriaapp.data.Reward
import be.industriaapp.data.Shift
import be.industriaapp.data.Toledo
import be.industriaapp.data.ToledoUpdate
import be.industriaapp.data.UpdateKind
import be.industriaapp.ui.CrewSource
import be.industriaapp.data.snapshotEvents
import be.industriaapp.ui.AlbumScreen
import be.industriaapp.ui.AlmaScreen
import be.industriaapp.ui.CourseColors
import be.industriaapp.ui.CourseSource
import be.industriaapp.ui.IndustriaScaffold
import be.industriaapp.ui.IndustriaTheme
import be.industriaapp.ui.LibrariesScreen
import be.industriaapp.ui.LocalCourseColors
import be.industriaapp.ui.MagazineScreen
import be.industriaapp.ui.Pages
import be.industriaapp.ui.ReaderScreen
import be.industriaapp.ui.RecupScreen
import be.industriaapp.ui.RoomForm
import be.industriaapp.ui.Tab
import be.industriaapp.ui.UiActions
import be.industriaapp.ui.loginFinished
import be.industriaapp.ui.opensInApp
import be.industriaapp.ui.readableHtml
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.time.Instant
import java.time.LocalDateTime
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-420dpi")
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val opened = mutableListOf<String>()
    private val saved = mutableListOf<Int>()
    private val connected = mutableListOf<String>()
    private val personal = mutableListOf<PersonalItem>()
    private var settings = Settings()
    private var wiezen by mutableStateOf(be.industriaapp.data.WiezenGame())
    private var songs by mutableStateOf(emptyList<be.industriaapp.data.Song>())
    private var circleRules by mutableStateOf(emptyMap<Int, be.industriaapp.data.CircleRule>())
    private var poepen by mutableStateOf(be.industriaapp.data.PoepenGame())
    private var linked: String? = null
    private var notes: be.industriaapp.ui.NoteActions? = null
    private val actions get() = UiActions(
        open = { opened += it }, email = {}, dial = {}, map = {}, share = {}, addToCalendar = {},
        toggleSaved = { saved += it }, toggleDarkMode = { opened += "dark" }, changeSettings = { settings = it }, savePersonal = { personal += it }, setWiezen = { wiezen = it }, setCircleRules = { circleRules = it }, setPoepen = { poepen = it }, rememberGame = { event, value -> opened += "$event $value" }, setSongs = { songs = it }, deletePersonal = { opened += "delete $it" }, setMember = { opened += "member $it" }, eraseEverything = { opened += "erase" }, refresh = {}, connect = { _, link -> connected += link }, disconnect = {}, logOut = {}, refreshToledo = {}, logOutToledo = {},
        openLink = { opened += it }, openCourseLink = { course, url -> opened += url; linked = course }, openFile = { _, _, file -> opened += file.name },
        play = { _, name -> opened += "play $name" }, deleteOldCourse = { opened += "forget ${it.name}" }, saveCourse = { opened += "save ${it.name}" }, usedSpace = { 1_200_000_000 }, notes = notes,
    )

    private fun lesson(title: String, day: Int, from: Int, to: Int) = CalendarEntry(
        title, LocalDateTime.of(2027, 2, day, from, 0), LocalDateTime.of(2027, 2, day, to, 0), "GT 03.14.01", CalendarSource.TIMETABLE,
    )

    private val fresh = AppState(now = LocalDateTime.of(2027, 2, 9, 8, 0), events = snapshotEvents)
    private val connectedState = fresh.copy(
        linked = setOf(CalendarSource.TIMETABLE),
        calendar = listOf(lesson("Example class A", 9, 9, 11), lesson("Example class B", 9, 13, 15), lesson("Example class C", 11, 14, 16)),
    )

    private val industriaPage = IndustriaPages.parse(
        javaClass.getResource("/industria-page.json")!!.readText(),
    )!!

    private val recup = Recup(
        RecupList.parse(org.jsoup.Jsoup.parse(javaClass.getResource("/recup.html")!!.readText())).sortedBy { it.date },
        RecupContact("Robin", "https://m.me/robin.example"),
    )

    private fun show(state: AppState, tab: Tab = Tab.HOME, toledo: ToledoState = ToledoState()) =
        compose.setContent { IndustriaTheme(state.darkMode) {
            val colors = CourseColors(toledo.courses.map { it.name }, state.calendar.map { it.title })
            CompositionLocalProvider(LocalCourseColors provides colors) { IndustriaScaffold(state.copy(poepen = poepen, circleRules = circleRules, songs = songs), toledo, source, actions, { if ("magazine" in it) IndustriaPages.parse(MAGAZINE_PAGE)!! else if ("media" in it) IndustriaPages.parse(MEDIA_PAGE)!! else industriaPage }, { recup }, startTab = tab, crew = crew) }
        } }

    private fun shot(name: String) {
        // The picture would otherwise show what was there before the last tap.
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$name.png")
    }

    @Test fun home() {
        show(connectedState)
        compose.onNodeWithText("Example class A").assertIsDisplayed()
        shot("home")
        compose.onNodeWithContentDescription("Switch to dark mode").performClick()
        assertEquals(listOf("dark"), opened)
    }

    @Test fun homeBeforeSetup() {
        show(fresh)
        shot("home-new")
    }

    @Test fun homeDark() {
        show(connectedState.copy(darkMode = true))
        compose.onNodeWithContentDescription("Switch to light mode").assertExists()
        shot("home-dark")
    }

    @Test fun eventsSearchSaveAndOpen() {
        show(connectedState, Tab.EVENTS)
        shot("events")
        compose.onNodeWithText("Search activities").performClick()
        compose.onNode(hasText("Search activities")).performTextInput("brabant")
        compose.onNodeWithText("Croque bevraging").assertDoesNotExist()
        compose.onNodeWithContentDescription("Save Group T Jobfair by Industria 2027").performClick()
        assertEquals(listOf(94), saved)
        compose.onNodeWithText("Group T Jobfair by Industria 2027").performClick()
        compose.onNodeWithText("Details and sign-up on Industria").performClick()
        assertEquals(listOf("https://app.industria.be/activities/94/"), opened)
        shot("event")
    }

    @Test fun agenda() {
        show(connectedState, Tab.AGENDA)
        compose.onNodeWithContentDescription("Tuesday 9 February, 3 planned").assertExists()
        shot("agenda")
        compose.onNodeWithContentDescription("Wednesday 10 February, 0 planned").performClick()
        compose.onNodeWithText("Nothing planned.").assertIsDisplayed()
    }

    private val source = object : CourseSource {
        override suspend fun contents(courseId: String, folder: String?) = if (folder == null) listOf(
            ContentItem("_1", "Slides", "", ContentKind.FOLDER, null),
            ContentItem("_2", "Practical information", "<p>Bring your <b>lab coat</b>. <a href='https://example.org'>Safety rules</a></p>", ContentKind.DOCUMENT, null),
            ContentItem("_3", "Quiz 1", "", ContentKind.TASK, null),
            ContentItem("_5", "Lesson recordings", "", ContentKind.RECORDINGS, null),
        ) else listOf(ContentItem("_4", "Week 1", "", ContentKind.FILE, null))

        override suspend fun attachments(courseId: String, contentId: String) =
            if (contentId == "_4") listOf(Attachment("_9", "week1.pdf", "application/pdf")) else emptyList()

        override suspend fun recordings(courseId: String) = listOf("Lesson 1: forces" to "1:25:30", "Lesson 2: moments and the balance of forces in a plane" to "58:12", "Exercises" to null).mapIndexed { i, (title, length) ->
            be.industriaapp.data.Archive.player("1_example$i").let { ContentItem(it, title, "", ContentKind.LINK, it, length = length) }
        }
        override suspend fun announcements(course: Course) = news
        override suspend fun grades(courseId: String) = listOf(Grade("1", "Lab report", "14.5 / 20", null), Grade("2", "Exam", null, null))
    }
    private val news = listOf(Announcement("1", "Example course A", "Room change", "<p>We meet in <i>03.14</i>.</p>", Instant.parse("2027-02-08T10:00:00Z")))
    @Test fun update() {
        val newer = be.industriaapp.data.AppUpdate(99, "9.9")
        show(fresh.copy(update = newer))
        compose.onNodeWithText("Version 9.9 is out").assertExists()
        shot("update")
        compose.onNodeWithText("Download").performClick()
        assertEquals(listOf(be.industriaapp.data.AppUpdate.DOWNLOAD), opened)
        compose.onNodeWithText("Not now").performClick()
        assertEquals(99, settings.skippedUpdate)
    }

    @Test fun skippedUpdate() {
        show(fresh.copy(update = be.industriaapp.data.AppUpdate(99, "9.9"), settings = Settings(skippedUpdate = 99)))
        compose.onNodeWithText("Version 9.9 is out").assertDoesNotExist()
    }

    @Test fun toledoDown() {
        show(fresh, Tab.TOLEDO, ToledoState(failed = true, down = true))
        compose.onNodeWithText("Your courses can't be reached right now").assertExists()
        compose.onNodeWithText("Try again").assertExists()
        shot("toledo-down")
        compose.onNodeWithText("Open my files in the Toledo archive").performClick()
        compose.onNodeWithText("Show my courses and updates").performClick()
        compose.onNodeWithText("Open Toledo's start page").performClick()
        compose.onNodeWithText("Log in with KU Leuven").performClick()
        assertEquals(listOf(be.industriaapp.data.Archive.LOGIN, Toledo.PORTAL_LOGIN, Toledo.PORTAL, Toledo.LOGIN), opened)
    }

    @Test fun toledoPortal() {
        val courses = listOf(Course("A", "Example course A", "", false, null), Course("B", "Example community", "", true, null))
        val updates = listOf(ToledoUpdate("1", "New slides", "Example course A", "A", UpdateKind.CONTENT, Instant.parse("2027-02-08T10:00:00Z")))
        show(fresh, Tab.TOLEDO, ToledoState(failed = true, down = true, portal = be.industriaapp.data.Portal(courses, updates)))
        compose.onNodeWithText("Show my courses and updates").assertDoesNotExist()
        shot("toledo-portal")
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("New slides"))
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Example community"))
        shot("toledo-portal-courses")
        compose.onNodeWithText("Example community").performClick()
        assertEquals(listOf(be.industriaapp.data.Archive.LOGIN), opened)
    }

    @Test fun toledoArchive() {
        val courses = listOf(Course("archive A", "Example course A", "A", false, null), Course("archive B", "Example community", "B", true, null))
        show(fresh, Tab.TOLEDO, ToledoState(failed = true, down = true, archive = courses))
        compose.onNodeWithText("Open my files in the Toledo archive").assertDoesNotExist()
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Example community"))
        shot("toledo-archive")
        compose.onNodeWithText("Example course A").performClick()
        compose.onNodeWithText("From Toledo's temporary archive", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Grades").assertDoesNotExist()
        shot("toledo-archive-course")
        compose.onNodeWithText("Save all files of this course").performClick()
        assertEquals(listOf("save Example course A"), opened)
    }

    @Test fun toledoRecordings() {
        show(connectedState, Tab.TOLEDO, signedIn)
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Example course A") and hasClickAction())
        compose.onNode(hasText("Example course A") and hasClickAction()).performClick()
        compose.onNodeWithText("Lesson recordings").performClick()
        compose.onNodeWithText("1:25:30", useUnmergedTree = true).assertExists()
        shot("toledo-recordings")
        compose.onNodeWithText("Lesson 1: forces").performClick()
        compose.onNodeWithText("Open this list on Toledo").performClick()
        assertEquals(listOf("play Lesson 1: forces", be.industriaapp.data.Gallery.url("_1_1")), opened)
    }

    /** What the student opened before is still there without internet. */
    @Test fun toledoKept() {
        show(connectedState, Tab.TOLEDO, signedIn.copy(signedIn = false, failed = true, keptAt = Instant.parse("2027-02-08T10:00:00Z")))
        compose.onNodeWithText("What you opened before is still here", substring = true).assertExists()
        compose.onNodeWithText("Try again").assertExists()
        shot("toledo-kept")
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Example course A") and hasClickAction())
        compose.onNode(hasText("Example course A") and hasClickAction()).performClick()
        compose.onNodeWithText("Kept on your phone", substring = true).assertIsDisplayed()
        shot("toledo-kept-course")
    }

    @Test fun deadlinesFailed() {
        show(fresh, Tab.TOLEDO, signedIn.copy(calendar = emptyList(), calendarFailed = true))
        compose.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText("Couldn't get your deadlines", substring = true))
        compose.onNodeWithText("Nothing due in the coming weeks.").assertDoesNotExist()
        shot("toledo-deadlines-failed")
    }

    private val signedIn = ToledoState(
        userId = "_9_1", news = news,
        courses = listOf(Course("_1_1", "Example course A", "A", false, null), Course("_2_1", "Example community", "B", true, null), Course("_3_1", "Example course C", "C", false, null), Course("_4_1", "Example course D", "D", false, null)),
        calendar = listOf(
            CalendarEntry("Example report", LocalDateTime.of(2027, 2, 12, 23, 59), LocalDateTime.of(2027, 2, 12, 23, 59), "Example course A", CalendarSource.TOLEDO),
        ),
    )

    @Test fun toledoLogin() {
        show(fresh, Tab.TOLEDO)
        shot("toledo-login")
        compose.onNodeWithText("Log in with KU Leuven").performClick()
        assertEquals(listOf(Toledo.LOGIN), opened)
    }

    @Test fun toledoCourse() {
        show(connectedState, Tab.TOLEDO, signedIn)
        shot("toledo")
        compose.onNodeWithText("Example community").assertExists()
        compose.onNode(hasText("Example course A") and hasClickAction()).performClick()
        compose.onNodeWithText("Practical information").performClick()
        shot("course")
        compose.onNode(hasText("Safety rules", substring = true)).performFirstLinkClick()
        assertEquals("https://example.org" to "Example course A", opened.removeAt(0).removeSuffix("/") to linked)
        compose.onNodeWithText("Slides").performClick()
        compose.onNodeWithText("Week 1").performClick()
        compose.onNodeWithText("week1.pdf").performClick()
        assertEquals(listOf("week1.pdf"), opened)
        compose.onNodeWithText("Grades").performClick()
        compose.onNodeWithText("14.5 / 20").assertIsDisplayed()
        shot("grades")
        compose.onNodeWithText("News").performClick()
        compose.onNodeWithText("Room change").performClick()
        compose.onNodeWithText("We meet in 03.14.", substring = true).assertIsDisplayed()
    }

    @Test fun oldCourses() {
        notes = be.industriaapp.ui.NoteActions({ listOf(be.industriaapp.data.Note("1", "Summary", "Course of last year", Instant.parse("2027-02-08T10:00:00Z"))) }, {}, {}, {}, { emptyList() }, { _, _ -> }, { _, _ -> }, {})
        show(connectedState, Tab.TOLEDO, signedIn.copy(old = listOf(signedIn.courses.first().copy(id = "_old", name = "Old course"))))
        val list = compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
        list.performScrollToNode(hasText("Old") and hasClickAction())
        compose.onNodeWithText("Old course").assertDoesNotExist()
        compose.onNode(hasText("Old") and hasClickAction()).performClick()
        list.performScrollToNode(hasText("Course of last year"))
        shot("old-courses")
        compose.onNode(hasText("Example course A") and hasClickAction()).assertDoesNotExist()
        compose.onNodeWithText("Course of last year").performClick()
        compose.onNodeWithText("Summary").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        list.performScrollToNode(hasText("Old course"))
        compose.onNodeWithText("Old course").performClick()
        compose.onNodeWithText("Slides").assertIsDisplayed()
        shot("old-course")
        compose.onNodeWithText("Delete this course from my phone").performClick()
        compose.onNodeWithText("Delete").performClick()
        assertEquals(listOf("forget Old course"), opened)
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-hdpi") fun toledoOnTablet() = tablet("tablet")

    @Test @Config(qualifiers = "w800dp-h1280dp-port-hdpi") fun toledoOnTabletUpright() = tablet("tablet-upright")

    private fun tablet(name: String) {
        val course = "Example course A"
        val all = listOf(
            be.industriaapp.data.Note("1", "week1", course, java.time.Instant.parse("2027-02-08T10:00:00Z")),
            be.industriaapp.data.Note("2", "Note 9 Feb", "Example course B", java.time.Instant.parse("2027-02-09T10:00:00Z")),
        )
        notes = be.industriaapp.ui.NoteActions({ all }, { opened += "open ${it.title}" }, { opened += "new $it" }, { opened += "import $it" }, { listOf(course, "Example course B") }, { note, to -> opened += "move ${note.title} $to" }, { note, title -> opened += "rename ${note.title} $title" }, { opened += "delete ${it.title}" }) { from, share -> opened += "export $from $share" }
        show(connectedState, Tab.TOLEDO, signedIn)
        shot("$name-toledo")
        compose.onNodeWithText("My notes").performClick()
        shot("$name-notes")
        compose.onNodeWithText("Import").performClick()
        shot("$name-import")
        compose.onNodeWithText("Choose PDF files").performClick()
        assertEquals("import null", opened.removeAt(opened.lastIndex))
        compose.onNodeWithText("Note 9 Feb").performClick()
        compose.onNodeWithText("New note").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText(course) and hasClickAction())
        compose.onNode(hasText(course) and hasClickAction()).performClick()
        compose.onNodeWithText("Slides").performClick()
        compose.onNodeWithText("Week 1").performClick()
        shot("$name-course")
        compose.onNodeWithText("week1.pdf").performClick()
        compose.onNodeWithText("My notes").performClick()
        compose.onNodeWithText("Note 9 Feb").assertDoesNotExist()
        compose.onNodeWithText("Export as zip").performClick()
        shot("$name-export")
        compose.onNodeWithText("Save").performClick()
        assertEquals("export $course false", opened.removeAt(opened.lastIndex))
        compose.onNodeWithText("New note").performClick()
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithText("Move to a course").performClick()
        shot("$name-move")
        compose.onNodeWithText("Example course B").performClick()
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete").performClick()
        assertEquals(listOf("open Note 9 Feb", "new null", "week1.pdf", "new $course", "move week1 Example course B", "delete week1"), opened)
    }

    @Test fun readsTeachersText() {
        assertEquals(
            "<a href=\"https://ultra.edu.kuleuven.cloud/bbcswebdav/x\">week 2.pdf</a>" +
                "<a href=\"https://ultra.edu.kuleuven.cloud/i.png\">Picture: Plan</a>",
            readableHtml("""<a href="/bbcswebdav/x" data-bbfile='{"linkName":"week 2.pdf"}'></a><img src="/i.png" alt="Plan">"""),
        )
    }

    @Test fun cutsTeachersTextIntoBlocks() {
        val page = Toledo.pageUrl("_1_1", "_2_1")
        val html = """
            <h4>Week 1</h4><div><p><em>This material is for personal use only.</em></p></div><p> </p>
            <div><a href="/bbcswebdav/a" data-bbfile='{"linkName":"slides.pdf"}'></a><br><a href="#" data-bbfile='{"resourceUrl":"/bbcswebdav/b"}'>notes.zip</a></div>
            <p>Read <a href="https://example.org/">this</a> first.</p>
            <p><a href="#" data-bbtype="embedded-app" data-bbfile='{"displayName":"Example clip"}'></a></p>
            <p><iframe title="Example lesson" src="https://kaltura-kaf.edu.kuleuven.cloud/browseandembed/index/media/entryid/1_example0/showDescription/false"></iframe></p>"""
        assertEquals(
            listOf(
                TeacherBlock.Words("Week 1", WordsKind.HEADING),
                TeacherBlock.Words("<em>This material is for personal use only.</em>", WordsKind.NOTICE),
                TeacherBlock.File("slides.pdf", Toledo.SITE + "/bbcswebdav/a", false),
                TeacherBlock.File("notes.zip", Toledo.SITE + "/bbcswebdav/b", false),
                TeacherBlock.Words("Read <a href=\"https://example.org/\">this</a> first.", WordsKind.TEXT),
                TeacherBlock.File("Watch the video: Example clip", page, true),
                TeacherBlock.File("Example lesson", be.industriaapp.data.Archive.player("1_example0"), true),
            ),
            teacherBlocks(html, page),
        )
        compose.setContent { IndustriaTheme { Surface { Box(Modifier.padding(24.dp)) { TeacherContent(html, {}, page) } } } }
        shot("teacher")
    }

    @Test fun walkthrough() {
        settings = Settings(toured = false)
        show(fresh.copy(settings = settings))
        compose.onNodeWithText("Welcome to Industria").assertIsDisplayed()
        shot("tour")
        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Log in with KU Leuven").performClick()
        assertEquals(listOf(Toledo.LOGIN), opened)
        shot("tour-toledo")
        repeat(4) {
            compose.onNodeWithText("Next").performClick()
            compose.waitForIdle()
        }
        shot("tour-last")
        compose.onNodeWithText("Get started").performClick()
        assertEquals(true, settings.toured)
    }

    @Test fun loginPages() {
        assertEquals(true, loginFinished(Toledo.LOGIN, "https://ultra.edu.kuleuven.cloud/ultra/course"))
        assertEquals(false, loginFinished(Toledo.LOGIN, "https://idp.kuleuven.be/idp/profile/SAML2/POST/SSO"))
        assertEquals(true, loginFinished(Toledo.PORTAL_LOGIN, "https://toledo.kuleuven.be/portal/#/home"))
        assertEquals(false, loginFinished(Toledo.PORTAL_LOGIN, "https://idp.kuleuven.be/idp/profile/SAML2/POST/SSO"))
        assertEquals(false, loginFinished(Toledo.PORTAL, "https://toledo.kuleuven.be/portal/#/home"))
        assertEquals(false, loginFinished(Toledo.LOGIN, "https://ultra.edu.kuleuven.cloud/auth-saml/saml/login"))
        assertEquals(true, opensInApp("https://kd.industria.be/modules/"))
        assertEquals(false, opensInApp("https://notindustria.be/"))
        assertEquals(false, opensInApp("http://industria.be/"))
    }

    @Test fun alma() {
        compose.setContent {
            IndustriaTheme {
                AlmaScreen(fresh.today, Settings(), { settings = it }, onBack = {}) { _, day ->
                    AlmaDay(if (day == fresh.today.plusDays(9)) listOf(Dish("Example lasagne", "Warm buffet", listOf("€6.15"), listOf("Vegan"), null)) else emptyList(), listOf(fresh.today, fresh.today.plusDays(8), fresh.today.plusDays(9)))
                }
            }
        }
        compose.onNodeWithText("Thursday 18 February").assertIsDisplayed()
        compose.onNodeWithText("Example lasagne").assertIsDisplayed()
        shot("alma")
        compose.onNodeWithContentDescription("Add Example lasagne to favourites").performClick()
        assertEquals(setOf("example lasagne"), settings.favouriteDishes)
        compose.onNodeWithContentDescription("Next day").performClick()
        compose.onNodeWithText("No menu for this day. The restaurant is probably closed.").assertIsDisplayed()
    }

    @Test fun addPersonalItem() {
        show(connectedState, Tab.AGENDA)
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("What").performTextInput("Example training")
        compose.onNodeWithText("Repeat every week").performClick()
        shot("personal")
        compose.onNodeWithText("Save").performClick()
        val item = personal.single()
        assertEquals("Example training", item.title)
        assertEquals(LocalDateTime.of(2027, 2, 9, 18, 0), item.start)
        assertEquals(LocalDateTime.of(2027, 2, 9, 19, 0), item.end)
        assertEquals(true, item.weekly)
    }

    @Test fun changePersonalItem() {
        val start = LocalDateTime.of(2027, 2, 2, 18, 0)
        show(connectedState.copy(personal = listOf(PersonalItem(7, "Example training", start, start.plusHours(2), "Example hall", weekly = true))), Tab.AGENDA)
        compose.onNodeWithContentDescription("Tuesday 9 February, 4 planned").assertExists()
        shot("agenda-personal")
        compose.onNodeWithText("Example training").performClick()
        compose.onNodeWithText("From 18:00").assertExists()
        compose.onNodeWithText("Delete every week").performScrollTo().performClick()
        assertEquals(listOf("delete 7"), opened)
    }

    @Test fun settings() {
        show(fresh.copy(settings = Settings(reminders = mapOf(PlanKind.SHIFT to 60))))
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.waitForIdle()
        shot("settings")
        compose.onNodeWithText("2 h").performClick()
        assertEquals(mapOf(PlanKind.SHIFT to 120), settings.reminders)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("Move Today up"))
        compose.onNodeWithContentDescription("Move Today up").performClick()
        assertEquals(listOf(HomeSection.ACTIVITIES, HomeSection.SHORTCUTS, HomeSection.TODAY, HomeSection.EXAMS, HomeSection.MAGAZINE, HomeSection.RECUP, HomeSection.ALMA, HomeSection.LIBRARY, HomeSection.PHOTOS), settings.home)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Nederlands"))
        compose.onNodeWithText("Nederlands").performClick()
        assertEquals("nl", settings.language)
    }

    @Test fun eraseEverything() {
        show(fresh)
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Erase all my data"))
        shot("settings-data")
        compose.onNodeWithText("Erase all my data").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(emptyList<String>(), opened)
        compose.onNodeWithText("Erase all my data").performClick()
        compose.onNodeWithText("Erase").performClick()
        assertEquals(listOf("erase"), opened)
    }

    @Test fun agendaSettings() {
        show(fresh.copy(settings = Settings(reminders = mapOf(PlanKind.SHIFT to 60))), Tab.AGENDA)
        compose.onNodeWithContentDescription("Agenda settings").performClick()
        shot("agenda-settings")
        compose.onNodeWithText("2 h").performClick()
        assertEquals(mapOf(PlanKind.SHIFT to 120), settings.reminders)
        compose.onNodeWithText("Language").assertDoesNotExist()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Choose calendars"))
        compose.onNodeWithContentDescription("Back").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Agenda settings").assertExists()
    }

    @Test fun dutch() {
        Lang.use("nl")
        show(connectedState.copy(signUps = setOf(76), shifts = be.industriaapp.data.MyShifts(11, emptyList())))
        compose.onNodeWithText("Dinsdag 9 februari", ignoreCase = true).assertIsDisplayed()
        compose.waitForIdle()
        shot("nl-home")
        listOf("Events", "Agenda", "Toledo", "Printen", "Industria").forEach {
            compose.onNode(hasText(it) and hasClickAction()).performClick()
            compose.waitForIdle()
            shot("nl-${it.lowercase()}")
        }
    }

    @Test fun french() {
        Lang.use("fr")
        show(connectedState.copy(signUps = setOf(76), shifts = be.industriaapp.data.MyShifts(11, emptyList())))
        compose.onNodeWithText("Mardi 9 février", ignoreCase = true).assertIsDisplayed()
        compose.waitForIdle()
        shot("fr-home")
        listOf("Events", "Agenda", "Toledo", "Imprimer", "Industria").forEach {
            compose.onNode(hasText(it) and hasClickAction()).performClick()
            compose.waitForIdle()
            shot("fr-${it.lowercase()}")
        }
    }

    @org.junit.After fun english() = Lang.use("en")

    @Test fun hiddenHomeSection() {
        show(connectedState.copy(settings = Settings(hidden = setOf(HomeSection.SHORTCUTS))))
        compose.onNodeWithText("KU Leuven Authenticator").assertDoesNotExist()
        compose.onNodeWithText("Example class A").assertIsDisplayed()
    }

    @Test fun libraries() {
        val shown = Libraries.parse(javaClass.getResource("/libraries.json")!!.readText(), fresh.today)
        compose.setContent { IndustriaTheme { LibrariesScreen(fresh.copy(now = fresh.now.withHour(14)), actions, onBack = {}) { shown } } }
        compose.onNodeWithText("312 of 700 seats taken").assertIsDisplayed()
        compose.waitForIdle()
        shot("libraries")
        compose.onNodeWithContentDescription("Show Arenberg Campus Library on Home").performClick()
        assertEquals("cba", settings.favouriteLibrary)
    }

    // Without its dialog, because Robolectric never becomes idle with a text field in a dialog window.
    @Test fun findRoom() {
        compose.setContent { IndustriaTheme { RoomForm { opened += it } } }
        compose.onNodeWithText("Find").assertIsNotEnabled()
        compose.onNodeWithText("Room number").performTextInput("03.13.05")
        compose.onNodeWithText("Find").performClick()
        assertEquals(listOf("https://www.kuleuven.be/kulag/nl/lokaal/861-02-031305/onderwijs"), opened)
    }

    @Test fun recupShifts() {
        compose.setContent { IndustriaTheme { RecupScreen(fresh.copy(now = LocalDateTime.of(2027, 2, 15, 22, 0)), actions, onAbout = {}, onBack = {}) { recup } } }
        compose.onNodeWithText("Tonight at Recup").assertIsDisplayed()
        compose.onNodeWithText("TESTPARTY").assertIsDisplayed()
        compose.waitForIdle()
        shot("recup")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Photographer"))
        compose.onNodeWithText("Photographer").performScrollTo().performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Photographer, 23:00 – 01:00"))
        shot("recup-shifts")
        compose.onAllNodesWithText("Photographer, 23:00 – 01:00")[0].performClick()
        assertEquals(listOf("https://m.me/robin.example"), opened)
    }

    @Test fun recupPrices() {
        val prices = listOf(
            RecupPriceGroup("Van 't vat", listOf(RecupPrice("Bier 25cl", "€1.50"), RecupPrice("Bier 1 meter", "€15.00"))),
            RecupPriceGroup("Sterke Drank", listOf(RecupPrice("Gin", null), RecupPrice("Bombay Sapphire", "€3.00"), RecupPrice("Rum", null), RecupPrice("Bacardi", "€3.00"))),
        )
        compose.setContent { IndustriaTheme { RecupScreen(fresh, actions, onAbout = {}, onBack = {}, prices = { prices }) { recup } } }
        compose.onNodeWithText("Our prices").performClick()
        compose.onNodeWithText("Bacardi").assertIsDisplayed()
        shot("recup-prices")
        compose.onAllNodesWithText("Van 't vat")[0].performClick()
        compose.onNodeWithText("Bacardi").assertDoesNotExist()
        compose.onNodeWithText("Open on Recup's site").performClick()
        assertEquals(listOf(RecupList.PRICES), opened)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Our prices").assertIsDisplayed()
    }

    @Test fun roomOfClass() {
        show(connectedState, Tab.AGENDA)
        compose.onNodeWithText("Example class A").performClick()
        assertEquals(listOf("https://www.kuleuven.be/kulag/nl/lokaal/861-02-031401/onderwijs"), opened)
    }

    @Test fun printing() {
        show(fresh, Tab.TOLEDO)
        compose.onNodeWithText("Print").performClick()
        compose.onNodeWithText("Your credit shows up here", substring = true).assertIsDisplayed()
        shot("print")
        compose.onNodeWithText("Print a document").performClick()
        assertEquals(listOf("https://print.kuleuven.be"), opened)
    }

    @Test fun crewPoints() {
        show(connectedState.copy(signUps = emptySet(), shifts = be.industriaapp.data.MyShifts(11, emptyList())), Tab.INDUSTRIA)
        compose.onNodeWithText("Your crew points").assertIsDisplayed()
        compose.onNodeWithText("11").assertIsDisplayed()
        shot("crew-points")
        compose.onNodeWithText("Rewards").performClick()
        compose.onNodeWithText("You have 11 points.").assertExists()
        compose.onNodeWithText("You have enough points").assertExists()
        compose.onNodeWithText("9 points to go").assertExists()
        shot("rewards")
        compose.onNodeWithText("Ask for a reward").performClick()
        compose.onNodeWithText("Earn more points with a shift").performClick()
        compose.onNodeWithText("Set up").assertExists()
        // Full, or already over.
        compose.onNodeWithText("Bar").assertDoesNotExist()
        compose.onNodeWithText("Clean up").assertDoesNotExist()
        shot("open-shifts")
        compose.onNodeWithText("Sign up").performClick()
        assertEquals(listOf("https://app.industria.be/shifts/rewards/", "https://app.industria.be/shifts/?a=76"), opened)
    }

    private val crew = CrewSource(
        {
            fun shift(title: String, day: Int, taken: Int) = OpenShift(
                Shift(title, LocalDateTime.of(2027, 2, day, 10, 0), LocalDateTime.of(2027, 2, day, 11, 0), null), "Example activity", 76, "Put everything ready", taken, 2, 1,
            )
            listOf(shift("Set up", 12, 0), shift("Bar", 12, 2), shift("Clean up", 8, 0))
        },
        { listOf(Reward("Example token", "A free drink", 1), Reward("Example shirt", null, 20)) },
    )

    @Test fun admin() {
        val account = connectedState.copy(signUps = emptySet(), shifts = be.industriaapp.data.MyShifts(11, emptyList()))
        show(account.copy(admin = true), Tab.INDUSTRIA)
        compose.onNodeWithText("Activities, shifts and members").performClick()
        shot("admin")
        compose.onNodeWithText("Shifts and rewards").performClick()
        // The shift that is over doesn't count.
        compose.onNodeWithText("2 of 4 places taken").performScrollTo().assertIsDisplayed()
        assertEquals(listOf("https://app.industria.be/admin/shifts/"), opened)
    }

    @Test fun ownFigureOnlyWhenLoggedIn() {
        show(connectedState.copy(signUps = null, figure = "{}"), Tab.INDUSTRIA)
        compose.onNodeWithText("That's you!").assertDoesNotExist()
    }

    @Test fun ownFigure() {
        show(connectedState.copy(signUps = emptySet(), figure = "{}"), Tab.INDUSTRIA)
        compose.onNodeWithText("That's you!").assertIsDisplayed()
        shot("figure")
        compose.onNodeWithText("Play Praesidium Run").performClick()
        compose.onNodeWithText("Praesidium Run").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Finger picker").assertIsDisplayed()
    }

    @Test fun gamesWithTheFigures() {
        // For everyone, also without a figure of their own.
        show(connectedState.copy(signUps = emptySet()), Tab.GAMES)
        shot("games-run")
        for (name in listOf("Les Sybelles", "Praesidium Run")) {
            compose.onNodeWithText(name).performClick()
            compose.onNodeWithText("Finger picker").assertDoesNotExist()
            compose.onNodeWithContentDescription("Back").performClick()
        }
        compose.onNodeWithText("Finger picker").assertIsDisplayed()
    }

    @Test fun gamesStartWithTheFigureAndTheRecords() {
        val told = mutableListOf<String>()
        val game = be.industriaapp.ui.FigureGame("Name", "page", "play", "{\"skin\":\"#fff\"}", mapOf("best" to 12, "times" to JSONObject("""{"Vallons": 90000}""")), true) { event, value -> told += "$event $value" }
        assertEquals("play({ look: {\"skin\":\"#fff\"}, team: [{\"id\":3}], \"best\":12,\"times\":{\"Vallons\":90000},\"lang\":\"en\",\"night\":true})", game.start("""{"team": [{"id": 3}]}"""))
        assertTrue(be.industriaapp.ui.FigureGame("Name", "page", "ski", null, emptyMap(), false) { _, _ -> }.start("{}").startsWith("ski({ look: null, team: [], "))
        game.tell("who", "3")
        assertEquals(listOf("who 3"), told)
    }

    @Test fun noAdmin() {
        show(connectedState.copy(signUps = emptySet()), Tab.INDUSTRIA)
        compose.onNodeWithText("Activities, shifts and members").assertDoesNotExist()
    }

    @Test fun toledoSpace() {
        show(connectedState)
        compose.onNodeWithContentDescription("Settings").performClick()
        val list = compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
        list.performScrollToNode(hasText("Now in use", substring = true))
        shot("settings-space")
        compose.onNodeWithText("No limit").performClick()
        assertEquals(0, settings.toledoSpace)
        assertEquals(0, Settings.read(settings.write()).toledoSpace)
        assertEquals(false, settings.toledoSaveVideos)
        compose.onNodeWithContentDescription("Save videos too").performClick()
        assertTrue(Settings.read(settings.write()).toledoSaveVideos)
    }

    @Test fun toledoNews() {
        val updates = (1..7).map { ToledoUpdate("$it", "Update $it", "Example course A", "A", UpdateKind.GRADE, Instant.parse("2027-02-08T10:00:00Z")) }
        show(fresh, Tab.TOLEDO, signedIn.copy(portal = be.industriaapp.data.Portal(emptyList(), updates, 12)))
        compose.onNodeWithText("12").assertExists()
        shot("toledo-news")
        val list = compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
        list.performScrollToNode(hasText("Show all 7"))
        compose.onNodeWithText("Show all 7").performClick()
        list.performScrollToNode(hasText("Update 7"))
        compose.onNodeWithText("Update 7").performClick()
        compose.onNodeWithText("What's new on Toledo").assertDoesNotExist()
    }

    @Test fun toledoNotificationsSetting() {
        show(fresh)
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(androidx.compose.ui.test.hasContentDescription("Notifications for new updates"))
        compose.onNodeWithContentDescription("Notifications for new updates").performClick()
        assertEquals(true, settings.toledoNews)
        assertEquals(true, Settings.read(settings.write()).toledoNews)
        shot("toledo-notifications")
    }

    @Test fun games() {
        show(fresh, Tab.GAMES)
        shot("games")
        compose.onNodeWithText("Finger picker").performClick()
        compose.onNodeWithText("2 teams").performClick()
        compose.mainClock.autoAdvance = false
        val area = compose.onNodeWithTag("fingers")
        area.performTouchInput { listOf(0.2f to 0.3f, 0.7f to 0.25f, 0.3f to 0.7f, 0.75f to 0.65f).forEachIndexed { i, (x, y) -> down(i, percentOffset(x, y)) } }
        compose.mainClock.advanceTimeBy(1800)
        shot("picker-waiting")
        compose.mainClock.advanceTimeBy(900)
        shot("picker-burst")
        compose.mainClock.advanceTimeBy(3000)
        shot("picker-teams")
        area.performTouchInput { repeat(4) { up(it) } }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("Touch the screen to go again").assertIsDisplayed()
        compose.onNodeWithText("One person").performClick()
        compose.mainClock.autoAdvance = false
        area.performTouchInput { down(0, percentOffset(0.3f, 0.3f)); down(1, percentOffset(0.7f, 0.6f)) }
        compose.mainClock.advanceTimeBy(2850)
        shot("picker-one")
        area.performTouchInput { up(0); up(1) }
    }

    @Test fun pimpampet() {
        show(fresh, Tab.GAMES)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Pimpampet"))
        compose.onNodeWithText("Pimpampet").performClick()
        compose.onNodeWithText("Player 1").performTextInput("Example A")
        shot("pimpampet-setup")
        compose.onNodeWithText("Start").performClick()
        compose.onNodeWithText("Example A: 0").assertIsNotEnabled()
        shot("pimpampet-question")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Spin").performClick()
        compose.mainClock.advanceTimeBy(500)
        shot("pimpampet-spinning")
        compose.mainClock.advanceTimeBy(4000)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Who was first?").assertExists()
        shot("pimpampet")
        compose.onNodeWithText("Example A: 0").performClick()
        compose.onNodeWithText("Example A: 1").assertIsNotEnabled()
        compose.onNodeWithText("Undo").performScrollTo().performClick()
        repeat(10) {
            if (it > 0) compose.onNodeWithText("Spin").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Example A: $it").performScrollTo().performClick()
        }
        compose.onNodeWithText("Won by").assertExists()
        shot("pimpampet-won")
        compose.onNodeWithText("Play again").performClick()
        compose.onNodeWithText("Example A: 0").assertExists()
    }

    /** Dutch has one letter more, so the colours don't come out even. */
    @Test fun pimpampetInDutch() {
        Lang.use("nl")
        show(fresh.copy(darkMode = true), Tab.GAMES)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Pimpampet"))
        compose.onNodeWithText("Pimpampet").performClick()
        compose.onNodeWithText("Starten").performClick()
        compose.onNodeWithText("Draaien").performClick()
        compose.onNodeWithText("Wie was het eerst?").assertExists()
        shot("pimpampet-dutch")
    }

    @Test fun circleOfDeath() {
        show(fresh, Tab.GAMES)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Circle of Death"))
        compose.onNodeWithText("Circle of Death").performClick()
        shot("circle-setup")
        compose.onNodeWithText("Never have I ever").performScrollTo()
        shot("circle-rules")
        compose.onNodeWithText("Never have I ever").performClick()
        compose.onNodeWithText("Name").performTextReplacement("Example rule")
        shot("circle-edit")
        compose.onNodeWithText("Save").performScrollTo().performClick()
        compose.onNodeWithText("Example rule").assertExists()
        assertEquals(setOf(6), circleRules.keys)
        compose.onNodeWithText("Start").performScrollTo().performClick()
        shot("circle-start")
        // A tap on the circle takes the card there, a tap in the middle does nothing.
        compose.onNodeWithTag("circle").performTouchInput { click(center) }
        compose.onNodeWithText("Player 1 takes a card").assertExists()
        compose.onNodeWithTag("circle").performTouchInput { click(percentOffset(0.5f, 0.06f)) }
        compose.onNodeWithTag("card").assertExists()
        repeat(20) { compose.onNodeWithText("Player ${(it + 1) % 4 + 1} takes a card").performScrollTo().performClick() }
        compose.onNodeWithTag("circle").performScrollTo()
        shot("circle")
        repeat(31) { compose.onNodeWithText("takes a card", substring = true).performScrollTo().performClick() }
        compose.onNodeWithText("takes a card", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("circle").performScrollTo()
        shot("circle-empty")
        compose.onNodeWithText("Play again").performScrollTo().performClick()
        compose.onNodeWithText("Player 1 takes a card").assertExists()
    }

    @Test fun bomb() {
        show(fresh, Tab.GAMES)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Ticking bomb"))
        compose.onNodeWithText("Ticking bomb").performClick()
        shot("bomb-ready")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Light the fuse").performClick()
        compose.mainClock.advanceTimeBy(5000)
        compose.onNodeWithText("Name one and pass it on!").assertExists()
        shot("bomb")
        compose.mainClock.advanceTimeBy(50_000)
        compose.onNodeWithText("BOOM!").assertExists()
        shot("bomb-boom")
        compose.mainClock.autoAdvance = true
    }

    private val examState = fresh.copy(
        loketExams = listOf(be.industriaapp.data.Exam("Example exam", LocalDateTime.of(2027, 2, 21, 9, 0), LocalDateTime.of(2027, 2, 21, 12, 0), "AV - 01.12 (aula)", "Written"), be.industriaapp.data.Exam("Example exam in June", LocalDateTime.of(2027, 6, 14, 9, 0), null)),
        personal = listOf(be.industriaapp.data.PersonalItem(7, "Example oral", LocalDateTime.of(2027, 2, 24, 14, 0), LocalDateTime.of(2027, 2, 24, 15, 0), exam = true)),
        phone = listOf(CalendarEntry("Dentist", LocalDateTime.of(2027, 2, 9, 17, 0), LocalDateTime.of(2027, 2, 9, 17, 30), null, CalendarSource.PHONE)),
    )

    @Test fun exams() {
        show(examState)
        compose.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText("In 12 days"))
        compose.onNodeWithText("And 1 more in this exam period").assertExists()
        shot("exam-home")
        compose.onNodeWithText("In 12 days").performClick()
        compose.onNodeWithText("in 15 days").assertExists()
        compose.onNodeWithText("Exam period of January 2027").assertExists()
        compose.onNodeWithText("Exam period of June 2027").assertExists()
        compose.onNodeWithText("Auditoriacomplex, Parkstraat 49, 3000 Leuven").assertExists()
        compose.onNodeWithText("Map").assertExists()
        compose.onNodeWithText("Room in the campus guide").assertExists()
        compose.onNodeWithText("Some places are incomplete", substring = true).assertDoesNotExist()
        shot("exams")
        compose.onNodeWithText("Example oral").performClick()
        compose.onNodeWithText("This is an exam").assertExists()
    }

    @Test fun incompleteExamPlaces() {
        show(examState.copy(loketExams = examState.loketExams.map { it.copy(location = "aula") }))
        compose.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText("In 12 days"))
        compose.onNodeWithText("In 12 days").performClick()
        compose.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText("Some places are incomplete", substring = true))
        shot("exams-incomplete")
    }

    @Test fun phoneCalendarInAgenda() {
        show(examState, Tab.AGENDA)
        compose.onNodeWithText("Dentist").assertExists()
        shot("agenda-phone")
        compose.onNodeWithText("Personal").performClick()
        compose.onNodeWithText("Dentist").assertDoesNotExist()
    }

    @Test fun search() {
        show(examState)
        compose.onNodeWithText("Search the app").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("ex")
        compose.onNodeWithText("Exams").assertExists()
        shot("search")
        compose.onNode(hasSetTextAction()).performTextReplacement("gaudeamus")
        compose.onNodeWithText("Gaudeamus igitur").performClick()
        compose.onNodeWithText("iuvenes dum sumus", substring = true).assertExists()
        shot("song")
    }

    @Test fun songbook() {
        show(fresh, Tab.INDUSTRIA)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Songbook"))
        compose.onNodeWithText("Songbook").performClick()
        shot("songs")
        compose.onNodeWithText("Industrialied").assertIsDisplayed()
        compose.onNodeWithText("Songs of other student associations").performClick()
        compose.onNodeWithText("Song of Alfa").performClick()
        assertEquals(be.industriaapp.data.kringSongs.first().url, opened.last())
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Add your own song"))
        compose.onNodeWithText("Add your own song").performClick()
        compose.onNodeWithText("Title").performTextInput("Example song")
        compose.onNodeWithText("Text").performTextInput("La la la")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("La la la").assertExists()
        assertEquals(listOf("Example song"), songs.map { it.title })
    }

    @Test fun poepen() {
        show(fresh, Tab.GAMES)
        compose.onNodeWithText("Oh Hell").performClick()
        shot("poepen-setup")
        compose.onNodeWithText("Start").performClick()
        compose.onNodeWithContentDescription("+ Player 2").performClick()
        // One trick and one bid: the dealer has to change something.
        compose.onNodeWithText("Play this round").assertIsNotEnabled()
        compose.onNodeWithContentDescription("+ Player 3").performClick()
        compose.onNodeWithText("Play this round").performClick()
        compose.onNodeWithText("Save round").assertIsNotEnabled()
        shot("poepen-play")
        compose.onNodeWithContentDescription("− Player 3").performClick()
        compose.onNodeWithText("Save round").performClick()
        compose.onNodeWithText("2 cards each").assertExists()
        shot("poepen-score")
    }

    @Test fun mexico() {
        show(fresh, Tab.GAMES)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Mexico"))
        compose.onNodeWithText("Mexico").performClick()
        compose.onAllNodes(hasSetTextAction())[1].performScrollTo().performTextInput("Example B")
        shot("mexico-names")
        fun roll() {
            compose.onNodeWithText("Throw").performScrollTo().performClick()
            compose.mainClock.advanceTimeBy(1500)
        }
        roll()
        compose.onNodeWithText("Throw 1 of 3", substring = true).assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Die ", substring = true)[0].performClick()
        compose.onNodeWithText("Stays").assertIsDisplayed()
        shot("mexico")
        compose.onNodeWithText("Done").performClick()
        // Another tab in between doesn't end the game.
        compose.onNodeWithText("Agenda").performClick()
        compose.onNodeWithText("Games").performClick()
        repeat(3) {
            roll()
            compose.onNodeWithText("Done").performClick()
        }
        compose.onNodeWithText("Next round").assertExists()
        compose.onNodeWithText("Example B").assertExists()
        shot("mexico-end")
        compose.onNodeWithText("Change names").performScrollTo().performClick()
        compose.onAllNodes(hasSetTextAction())[1].performTextReplacement("Example C")
        shot("mexico-renaming")
        compose.onNodeWithText("Save names").performScrollTo().performClick()
        compose.onNodeWithText("Example C").assertExists()
    }

    @Test fun fourInARow() {
        show(fresh, Tab.GAMES)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Four in a row"))
        compose.onNodeWithText("Four in a row").performClick()
        listOf(1, 2, 1, 2, 3, 3, 1, 2).forEach { compose.onNodeWithContentDescription("Column $it", substring = true).performClick() }
        compose.onNodeWithText("Red's turn").assertExists()
        shot("four")
        compose.onNodeWithContentDescription("Column 1, Red, Red, Red").performClick()
        compose.onNodeWithText("Red wins!").assertExists()
        shot("four-won")
        compose.onNodeWithText("Phone, hard").performClick()
        compose.onNodeWithContentDescription("Column 4").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Your turn. You are red.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Take back").performClick()
        compose.onNodeWithContentDescription("Column 4").assertExists()
    }

    @Test fun chess() {
        show(fresh, Tab.GAMES)
        fun tap(square: String) = compose.onNodeWithContentDescription("$square", substring = true).performClick()
        fun move(from: String, to: String) { tap(from); tap(to) }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Chess"))
        compose.onNodeWithText("Chess").performClick()
        move("e2", "e4")
        move("d7", "d5")
        tap("e4")
        compose.onNodeWithContentDescription("d5, black pawn, possible move").assertExists()
        shot("chess")
        tap("d5")
        move("c7", "c6"); move("d5", "c6"); move("a7", "a6"); move("c6", "b7"); move("a6", "a5"); tap("b7"); tap("a8")
        compose.onNodeWithText("Knight").assertExists()
        shot("chess-promotion")
        compose.onNodeWithText("Queen").performClick()
        compose.onNodeWithContentDescription("a8, white queen").assertExists()
        compose.onNodeWithText("New game").performClick()
        move("f2", "f3"); move("e7", "e5"); move("g2", "g4"); move("d8", "h4")
        compose.onNodeWithText("Checkmate. Black wins!").assertExists()
        shot("chess-mate")
        compose.onNodeWithText("Phone, hard").performClick()
        move("e2", "e4")
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Your turn. You are white.").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun undercover() {
        show(fresh, Tab.GAMES)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Undercover"))
        compose.onNodeWithText("Undercover").performClick()
        shot("undercover-setup")
        compose.onNodeWithText("Start").performClick()
        shot("undercover-pass")
        repeat(5) {
            compose.onNodeWithText("Show my word").performClick()
            if (it == 0) shot("undercover-word")
            compose.onNodeWithText("Hide it and pass on").performClick()
        }
        shot("undercover-vote")
        // Everyone out in turn, until one side has won.
        for (i in 1..5) {
            if (compose.onAllNodesWithText("Won by").fetchSemanticsNodes().isNotEmpty()) break
            compose.onNode(hasText("Player $i") and hasClickAction()).performClick()
            if (i == 1) shot("undercover-out")
            compose.onNodeWithText("Go on").performClick()
        }
        compose.onNodeWithText("Won by").assertExists()
        shot("undercover-end")
    }

    @Test fun wiezenScore() {
        wiezen = be.industriaapp.data.WiezenGame(listOf("An", "Bo", "Cas", ""))
        compose.setContent { IndustriaTheme { be.industriaapp.ui.WiezenScreen(wiezen, { wiezen = it }) {} } }
        compose.onNodeWithText("Add a round").performClick()
        compose.onNodeWithText("An").performClick()
        compose.onNodeWithText("Cas").performClick()
        compose.onNodeWithContentDescription("+ tricks").performClick()
        shot("wiezen-add")
        compose.onNodeWithText("Save round").performClick()
        assertEquals(listOf(11, -11, 11, -11), wiezen.totals)
        compose.onNodeWithText("Add a round").performClick()
        compose.onNodeWithText("Misère").performClick()
        compose.onNodeWithText("Player 4").performClick()
        // A bid counts as made until the player is tapped below "Who made it?".
        compose.onAllNodesWithText("Player 4")[1].performClick()
        compose.onNodeWithText("Save round").performClick()
        assertEquals(listOf(23, 1, 23, -47), wiezen.totals)
        shot("wiezen")
        compose.onNodeWithText("Names and points").performClick()
        shot("wiezen-points")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Plain wiezen").performClick()
        compose.onNodeWithText("Add a round").performClick()
        compose.onNodeWithText("Alone").performClick()
        compose.onNodeWithText("Bo").performClick()
        shot("wiezen-plain-add")
        compose.onNodeWithText("Save round").performClick()
        assertEquals(listOf(-2, 6, -2, -2), wiezen.totals)
        shot("wiezen-plain")
    }

    @Test fun startsWhereAWidgetPoints() {
        var start by mutableStateOf<String?>(StartPage.RECUP)
        compose.setContent { IndustriaTheme { IndustriaScaffold(fresh, ToledoState(), source, actions, { industriaPage }, { recup }, start = start, onStarted = { start = null }) } }
        compose.onNodeWithText("Our prices").assertIsDisplayed()
        start = StartPage.PRINT
        compose.onNodeWithText("Print a document").assertIsDisplayed()
        start = StartPage.EVENT + 76
        compose.onNodeWithText("Details and sign-up on Industria").assertExists()
    }

    @Test fun homeCards() {
        show(connectedState)
        val list = compose.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("KU Leuven Authenticator")))
        list.performScrollToNode(hasText("T-magazine"))
        compose.waitForIdle()
        shot("home-cards")
        compose.onNodeWithText("Newest issue: Week 3 & 4").assertIsDisplayed()
        list.performScrollToNode(hasText("Photos"))
        compose.waitForIdle()
        shot("home-photos")
        compose.onNode(hasText("Monday 15 February: BIG QUIZ")).assertIsDisplayed()
        compose.onNodeWithText("Recup").performClick()
        // Back to the same place on Home.
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Example party").assertIsDisplayed()
        compose.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("KU Leuven Authenticator"))).performScrollToNode(hasText("Newest issue: Week 3 & 4"))
        compose.onNodeWithText("Newest issue: Week 3 & 4").performClick()
        compose.onNodeWithText("Industria's student magazine, every two weeks.").assertIsDisplayed()
    }

    @Test fun album() {
        var asked = 0
        fun photos(range: IntRange) = range.map { Photo("https://images.example/$it-medium.jpg", "https://images.example/$it-xxlarge.jpg") }
        compose.setContent { IndustriaTheme { AlbumScreen({
            asked++
            AlbumPart("Example party", if (asked == 2) throw java.io.IOException() else if (asked > 6) emptyList() else photos(asked * 8..asked * 8 + 7))
        }, { opened += "website" }, { opened += "back" }) } }
        compose.onNodeWithText("Couldn't load the photos", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Open the website").performClick()
        compose.onNodeWithText("Try again").performClick()
        compose.waitForIdle()
        shot("album")
        val grid = compose.onNode(hasScrollToIndexAction())
        grid.performScrollToIndex(20)
        compose.waitForIdle()
        grid.performScrollToNode(hasContentDescription("Photo 40"))
        compose.onNodeWithContentDescription("Photo 40").performClick()
        compose.onNodeWithText("40").assertIsDisplayed()
        shot("photo")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Photo 40").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("website", "back"), opened)
    }

    @Test fun magazine() {
        var issue = ""
        compose.setContent { IndustriaTheme { MagazineScreen(actions, { IndustriaPages.parse(MAGAZINE_PAGE)!! }, { issue = it.title }, {}, {}) } }
        compose.onNodeWithText("Week 3 & 4").assertIsDisplayed()
        shot("magazine")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Week 1 & 2"))
        compose.onNodeWithText("Week 1 & 2").performClick()
        assertEquals("Week 1 & 2", issue)
    }

    @Test fun reader() {
        val pages = object : Pages {
            override val count = 3
            override suspend fun draw(page: Int, width: Int) = android.graphics.Bitmap.createBitmap(width, width * 7 / 5, android.graphics.Bitmap.Config.ARGB_8888)
                .apply { eraseColor(listOf(0xFFB4233C, 0xFF2747A8, 0xFF15803D)[page].toInt()) }
            override fun close() = Unit
        }
        compose.setContent { IndustriaTheme { ReaderScreen("Week 3 & 4", { pages }) {} } }
        compose.onNodeWithText("1 / 3").assertIsDisplayed()
        shot("reader")
        compose.onNodeWithContentDescription("Page 1").performTouchInput { swipeLeft() }
        compose.onNodeWithText("2 / 3").assertIsDisplayed()
        // While zoomed in, a swipe moves the page instead of turning it.
        compose.onNodeWithContentDescription("Page 2").performTouchInput { doubleClick() }
        compose.waitForIdle()
        shot("reader-zoomed")
        compose.onNodeWithContentDescription("Page 2").performTouchInput { swipeLeft(center.x + 40, center.x - 40) }
        compose.onNodeWithText("2 / 3").assertIsDisplayed()
    }

    @Test fun printCredit() {
        show(fresh.copy(printCredit = be.industriaapp.data.PrintCredit("€2,35", LocalDateTime.of(2027, 2, 9, 7, 45))), Tab.TOLEDO)
        compose.onNodeWithText("Print").performClick()
        compose.onNodeWithText("€2,35").assertIsDisplayed()
        compose.onNodeWithText("Last checked: Today, 07:45").assertIsDisplayed()
        shot("print-credit")
    }

    @Test fun shiftInAgenda() {
        val start = LocalDateTime.of(2027, 2, 9, 18, 0)
        val shift = be.industriaapp.data.Shift("Example shift", start, start.plusHours(2), "Atrium")
        show(connectedState.copy(shifts = be.industriaapp.data.MyShifts(11, listOf(shift))), Tab.AGENDA)
        compose.onNodeWithText("Your shift · Atrium").assertIsDisplayed()
        shot("agenda-shift")
        compose.onNodeWithText("Example shift").performClick()
        assertEquals(listOf("https://app.industria.be/shifts/me/"), opened)
    }

    @Test fun industriaAccount() {
        show(fresh)
        compose.onNodeWithContentDescription("Your Industria account").performClick()
        compose.onNodeWithText("Log in").performClick()
        assertEquals(listOf("https://app.industria.be/user/login/?next=/activities/me/"), opened)
        shot("account")
    }

    @Test fun signedUp() {
        show(connectedState.copy(signUps = setOf(76)), Tab.EVENTS)
        compose.onNodeWithText("Signed up").performClick()
        compose.onNodeWithText("You're signed up").assertIsDisplayed()
        compose.onNodeWithText("Group T Jobfair by Industria 2027").assertDoesNotExist()
        shot("signed-up")
    }

    @Test fun association() {
        show(fresh, Tab.INDUSTRIA)
        shot("industria")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("I'm already a member"))
        compose.onNodeWithText("I'm already a member").performClick()
        assertEquals(listOf("member true"), opened)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("PAL sessions"))
        compose.onNodeWithText("PAL sessions").performClick()
        compose.onNodeWithText("Studying together").assertIsDisplayed()
        shot("industria-page")
        compose.onNodeWithText("Is it free?").performClick()
        compose.onNodeWithText("Yes, always.").assertIsDisplayed()
        compose.onNodeWithText("Email us").performClick()
        assertEquals("mailto:someone@example.com", opened.last())
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("PAL sessions").assertIsDisplayed()
    }

    @Test fun associationDark() {
        show(fresh.copy(signUps = setOf(76), memberYear = 2026, darkMode = true), Tab.INDUSTRIA)
        compose.onNodeWithText("Your sign-ups").assertIsDisplayed()
        shot("industria-dark")
    }

    @Test fun associationForMember() {
        show(fresh.copy(signUps = setOf(76), memberYear = 2026), Tab.INDUSTRIA)
        compose.onNodeWithText("Your sign-ups").assertIsDisplayed()
        compose.onNodeWithText("You're signed up").assertIsDisplayed()
        shot("industria-member")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("You're a member"))
        compose.onNodeWithText("Become a member").assertDoesNotExist()
        shot("industria-member2")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("PAL sessions"))
        compose.onNodeWithText("PAL sessions").performClick()
        compose.onNodeWithText("Save on books").assertDoesNotExist()
    }

    @Test fun membershipFromAccount() {
        show(fresh.copy(signUps = setOf(76), accountYear = 2026), Tab.INDUSTRIA)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("According to your Industria account."))
        compose.onNodeWithText("You're a member").assertExists()
        compose.onNodeWithText("I'm not a member").assertDoesNotExist()
        shot("industria-member3")
    }

    @Config(qualifiers = "w360dp-h740dp")
    @Test fun narrowPhone() {
        show(connectedState)
        shot("home-narrow")
    }

    @Config(qualifiers = "w384dp-h800dp", fontScale = 1.1f)
    @Test fun phoneWithSlightlyLargerText() {
        show(connectedState)
        shot("home-larger")
    }

    @Config(qualifiers = "w320dp-h640dp", fontScale = 1.5f)
    @Test fun smallPhoneWithLargeText() {
        show(connectedState)
        shot("home-small")
    }
}
