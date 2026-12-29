package be.industriaapp

import android.graphics.Bitmap
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import be.industriaapp.data.Note
import be.industriaapp.data.NoteContent
import be.industriaapp.data.NotePage
import be.industriaapp.data.NotePdf
import be.industriaapp.data.Notes
import be.industriaapp.data.Paper
import be.industriaapp.data.Picture
import be.industriaapp.data.Shapes
import be.industriaapp.data.Spot
import be.industriaapp.data.Stroke
import be.industriaapp.data.Words
import be.industriaapp.ui.IndustriaTheme
import be.industriaapp.ui.NoteArt
import be.industriaapp.ui.NoteScreen
import be.industriaapp.ui.NoteState
import be.industriaapp.ui.NoteTools
import be.industriaapp.ui.NoteView
import be.industriaapp.ui.markPicture
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import kotlin.math.cos
import kotlin.math.sin

/** On the screen of a tablet, like a Galaxy Tab. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-hdpi")
class NotesTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    @get:Rule val folder = TemporaryFolder()
    private val view = NoteView()
    private val tools = NoteTools(null)
    private val slides = NoteContent.of(listOf(0.5625f, 0.5625f, 0.5625f))
    private var time = 1_000L
    private var button = false

    private fun stroke(vararg spots: Pair<Number, Number>, color: Int = 0xFF111111.toInt(), marker: Boolean = false, size: Float = 3f) =
        Stroke(color, marker, spots.flatMap { listOf(it.first.toFloat(), it.second.toFloat(), size) }.toFloatArray())

    private val art = NoteArt { page, width, part ->
        Bitmap.createBitmap(part.width, part.height, Bitmap.Config.ARGB_8888).also {
            it.eraseColor(android.graphics.Color.WHITE)
            android.graphics.Canvas(it).apply {
                translate(-part.left.toFloat(), -part.top.toFloat())
                scale(width / 1000f, width / 1000f)
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2747A8.toInt(); textSize = 44f }
                drawText("Example slide ${page + 1}", 70f, 100f, paint)
                paint.textSize = 26f
                paint.color = 0xFF333333.toInt()
                listOf("Force is mass times acceleration", "Energy is never lost", "Entropy only grows").forEachIndexed { i, line -> drawText("•  $line", 90f, 190f + 60 * i, paint) }
            }
        }
    }

    private fun show(content: NoteContent, samsung: Boolean = true) = NoteState(content).also { state ->
        compose.setContent {
            IndustriaTheme {
                NoteScreen("Example lecture 3", state, tools, art, {}, {}, if (samsung) ({}) else null, {}, { null }, button = { button }, view = view)
            }
        }
        compose.waitForIdle()
    }

    /** Touches the page as the tablet does, at places on page [page]. */
    private fun touch(spots: List<Pair<Number, Number>>, tool: Int = MotionEvent.TOOL_TYPE_STYLUS, buttons: Int = 0, page: Int = 0, hold: Boolean = false, release: Boolean = false) {
        val area = compose.onNodeWithTag("pages").fetchSemanticsNode().boundsInWindow
        compose.runOnUiThread {
            val root: View = compose.activity.window.decorView
            val down = time
            // Where the page is now, because it moves along with a finger.
            val place = view.place(page)
            fun send(action: Int, at: Pair<Number, Number>, pressure: Float) {
                val coordinates = MotionEvent.PointerCoords().apply {
                    x = area.left + place.left + at.first.toFloat() / 1000 * place.width
                    y = area.top + place.top + at.second.toFloat() / 1000 * place.width
                    this.pressure = pressure
                    size = 1f
                }
                val pointer = MotionEvent.PointerProperties().apply { id = 0; toolType = tool }
                root.dispatchTouchEvent(MotionEvent.obtain(down, time, action, 1, arrayOf(pointer), arrayOf(coordinates), 0, buttons, 1f, 1f, 1, 0, if (tool == MotionEvent.TOOL_TYPE_FINGER) InputDevice.SOURCE_TOUCHSCREEN else InputDevice.SOURCE_STYLUS, 0))
                time += 8
            }
            if (!release) send(MotionEvent.ACTION_DOWN, spots.first(), 0.4f)
            if (!release) spots.drop(1).forEachIndexed { i, it -> send(MotionEvent.ACTION_MOVE, it, 0.3f + 0.5f * i / spots.size) }
            if (!hold) send(MotionEvent.ACTION_UP, spots.last(), 0f)
        }
        compose.waitForIdle()
    }

    private fun line(from: Pair<Int, Int>, to: Pair<Int, Int>, steps: Int = 20) = (0..steps).map { from.first + (to.first - from.first) * it / steps to from.second + (to.second - from.second) * it / steps }
    private fun wave(x: Int, y: Int, length: Int) = (0..length / 3).map { x + it * 3 to y + (12 * sin(it / 2.0)).toInt() }
    private fun NoteState.on(page: Int) = content.marks[page].orEmpty()

    private fun shot(name: String) {
        // The sharp part comes a moment after the page stands still.
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$name.png")
    }

    @Test fun `writes with the pen and scrolls with a finger`() {
        val state = show(slides)
        compose.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        touch(wave(480, 180, 300))
        assertEquals(1, state.on(0).size)
        // A hand on the screen writes nothing.
        touch(line(600 to 400, 600 to 100), MotionEvent.TOOL_TYPE_FINGER)
        assertEquals(1, state.on(0).size)
        assertTrue(view.place(0).top < 0)
        compose.onNodeWithContentDescription("Undo").assertIsEnabled().performClick()
        assertEquals(0, state.on(0).size)
        compose.onNodeWithContentDescription("Redo").performClick()
        assertEquals(1, state.on(0).size)
        compose.onNodeWithContentDescription("Write with your finger").performClick()
        compose.runOnUiThread { view.goTo(1) }
        touch(line(100 to 200, 400 to 200), MotionEvent.TOOL_TYPE_FINGER, page = 1)
        assertEquals(1, state.on(1).size)
    }

    @Test fun `each pen has its own colour`() {
        val state = show(slides)
        compose.onNodeWithContentDescription("Red").performClick()
        touch(wave(450, 170, 250))
        compose.onNodeWithContentDescription("Highlighter").performClick()
        touch(line(90 to 242, 400 to 242))
        compose.onNodeWithContentDescription("Fountain pen").performClick()
        compose.onNodeWithContentDescription("Blue").performClick()
        compose.onNodeWithContentDescription("Size 4").performClick()
        touch(wave(450, 300, 330))
        compose.onNodeWithContentDescription("Pen").performClick()
        compose.onNodeWithContentDescription("All colours").performClick()
        shot("notes-colours")
        compose.onNodeWithContentDescription("Colour 34").performClick()
        touch((0..40).map { 780 + (70 * cos(it / 6.4)).toInt() to 430 + (70 * sin(it / 6.4)).toInt() })
        val marks = state.on(0).map { it as Stroke }
        assertEquals(listOf(0xFFE11D2E.toInt(), 0xFFFFE94A.toInt(), 0xFF1D4ED8.toInt()), marks.take(3).map { it.color })
        assertEquals(listOf(false, true, false, false), marks.map { it.highlighter })
        // Pressing harder makes the fountain pen thicker, and not the others.
        assertTrue(marks[2].points[5] < marks[2].points[marks[2].points.size - 1])
        assertEquals(marks[0].points[2], marks[0].points.last())
        assertEquals(marks[3].color, tools.color)
        compose.onNodeWithContentDescription("Your own colour").assertIsDisplayed()
        shot("notes")
    }

    @Test fun `the button on the pen erases`() {
        val state = show(slides.on(0, listOf(stroke(300 to 100, 300 to 500), stroke(500 to 100, 500 to 500))))
        touch(line(250 to 300, 350 to 300), buttons = MotionEvent.BUTTON_STYLUS_PRIMARY)
        assertEquals(1, state.on(0).size)
        // As older Samsung tablets tell it.
        button = true
        touch(line(450 to 300, 550 to 300))
        assertEquals(0, state.on(0).size)
        button = false
        // After that, the pen writes again.
        touch(line(450 to 300, 550 to 300))
        assertEquals(1, state.on(0).size)
    }

    @Test fun `erases only what it touches`() {
        val state = show(slides.on(0, listOf(stroke(*line(100 to 200, 500 to 200, 100).toTypedArray()), stroke(100 to 210, 500 to 210, marker = true, size = 30f))))
        compose.onNodeWithContentDescription("Eraser").performClick()
        compose.onNodeWithText("Only what you touch").performClick()
        touch(listOf(300 to 200, 301 to 200))
        val black = state.on(0).map { it as Stroke }.filter { !it.highlighter }
        assertEquals(2, black.size)
        assertTrue(black[0].area.right < 300 && black[1].area.left > 300)
        compose.onNodeWithContentDescription("Undo").performClick()
        compose.onNodeWithText("Only highlighter").performClick()
        compose.onNodeWithText("Whole lines").performClick()
        touch(listOf(300 to 205, 301 to 205))
        assertEquals(listOf(false), state.on(0).map { (it as Stroke).highlighter })
        compose.onNodeWithText("Clear this page").performClick()
        assertEquals(0, state.on(0).size)
    }

    @Test fun `selects and moves`() {
        val state = show(slides.on(0, listOf(stroke(*wave(200, 200, 90).toTypedArray()), stroke(700 to 100, 800 to 100))))
        compose.onNodeWithContentDescription("Select").performClick()
        touch(line(150 to 150, 350 to 150) + line(350 to 150, 350 to 260) + line(350 to 260, 150 to 260) + line(150 to 260, 150 to 150))
        shot("notes-select")
        val before = state.on(0)[0].area
        touch(line(240 to 200, 440 to 300))
        val after = state.on(0)[0].area
        assertEquals(200f, after.left - before.left, 1f)
        assertEquals(100f, after.top - before.top, 1f)
        // By its corner it gets larger.
        touch(line(after.right.toInt() to after.bottom.toInt(), (after.right + after.width).toInt() to after.bottom.toInt()))
        assertEquals(after.width * 2, state.on(0)[0].area.width, 3f)
        compose.onNodeWithContentDescription("Green").performClick()
        assertEquals(0xFF15803D.toInt(), (state.on(0)[0] as Stroke).color)
        compose.onNodeWithContentDescription("Copy").performClick()
        compose.onNodeWithContentDescription("Paste").performClick()
        assertEquals(3, state.on(0).size)
        compose.onNodeWithContentDescription("Delete").performClick()
        assertEquals(2, state.on(0).size)
        // A tap selects one thing.
        touch(listOf(750 to 100))
        compose.onNodeWithContentDescription("Delete").performClick()
        assertEquals(1, state.on(0).size)
    }

    @Test fun `types text and adds pages`() {
        val state = show(slides)
        compose.onNodeWithContentDescription("Type text").performClick()
        touch(listOf(550 to 400))
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Exam question!")
        compose.onNodeWithText("Done").performClick()
        val words = state.on(0).single() as Words
        assertEquals("Exam question!", words.text)
        assertTrue(words.width in 60f..400f && words.height > 15)
        shot("notes-text")
        compose.onNodeWithContentDescription("Pages").performClick()
        compose.onNodeWithText("Squared").performClick()
        assertEquals(listOf(0, null, 1, 2), state.content.pages.map { it.pdf })
        assertEquals(Paper.SQUARED, state.content.pages[1].paper)
        compose.onNodeWithText("2 / 4").performClick()
        shot("notes-pages")
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithContentDescription("Pages").performClick()
        compose.onNodeWithText("Delete").performClick()
        assertEquals(3, state.content.pages.size)
    }

    @Test fun `a line gets straight when the pen stays still`() {
        val state = show(slides)
        compose.mainClock.autoAdvance = false
        val rough = (0..40).map { 200 + it * 10 to 300 + (4 * sin(it / 3.0)).toInt() }
        touch(rough, hold = true)
        compose.mainClock.advanceTimeBy(700)
        compose.mainClock.autoAdvance = true
        shot("notes-line")
        touch(rough.takeLast(1), release = true)
        val neat = state.on(0).single() as Stroke
        assertEquals(1, (0 until neat.size).map { neat.spot(it).y }.distinct().size)
    }

    @Test fun shapes() {
        val circle = (0..60).map { 400 + (100 + it % 5) * cos(it / 9.5) to 300 + (98 + it % 4) * sin(it / 9.5) }
        val round = Shapes.neat(stroke(*circle.toTypedArray()))!!
        assertEquals(200f, round.area.width, 12f)
        assertTrue(round.size > 72)
        val square = line(100 to 100, 303 to 104) + line(303 to 104, 298 to 251) + line(298 to 251, 102 to 247) + line(102 to 247, 104 to 108)
        val box = Shapes.neat(stroke(*square.toTypedArray()))!!
        assertTrue((0 until box.size).all { i -> box.spot(i).let { it.x == 100f || it.x == 303f || it.y == 100f || it.y == 251f } })
        val three = line(200 to 100, 300 to 300) + line(300 to 300, 100 to 295) + line(100 to 295, 198 to 104)
        assertNotNull(Shapes.neat(stroke(*three.toTypedArray())))
        // Handwriting stays as it is.
        assertNull(Shapes.neat(stroke(*wave(100, 100, 200).map { it.first to it.second * 3 }.toTypedArray())))
    }

    @Test fun `zooms with two fingers and stays on the page`() {
        show(slides)
        compose.runOnUiThread { view.zoom(3f, androidx.compose.ui.geometry.Offset(400f, 300f)) }
        shot("notes-zoom")
        assertEquals(3f, view.scale)
        compose.runOnUiThread { view.move(100_000f, 100_000f) }
        assertEquals(0f, view.place(0).left, 0.1f)
        compose.runOnUiThread { view.move(-100_000f, -100_000f) }
        assertEquals(view.size.width.toFloat(), view.place(2).right, 1f)
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-port-hdpi") fun upright() {
        val state = show(NoteContent.blank())
        touch(wave(100, 100, 500))
        touch(wave(100, 180, 420))
        assertEquals(2, state.on(0).size)
        shot("notes-upright")
    }

    @Test fun `keeps notes and finds them again`() {
        val notes = Notes(folder.newFolder())
        val pdf = folder.newFile("a.pdf").apply { writeText("pdf") }
        val note = Note("id", "Lecture", "Example course", Instant.now())
        val first = slides.on(0, listOf(stroke(1 to 2, 3 to 4, color = -5), stroke(5 to 6, marker = true)))
        notes.save(note, first, null, pdf)
        val second = first.addPage(0, Paper.DOTTED).let { it.on(it.pages[1].id, listOf(Words("é 🙂", 7, 20f, 1f, 2f, 30f, 40f), Picture("p", 1f, 2f, 3f, 4f))) }
        notes.save(note, second, first, pdf)
        val read = notes.content("id")!!
        assertEquals(second.pages, read.pages)
        assertEquals(second.marks[3], read.marks[3])
        val line = read.marks[0]!![0] as Stroke
        assertEquals(listOf(1f, 2f, 3f, 3f, 4f, 3f), line.points.toList())
        assertEquals(-5, line.color)
        assertTrue((read.marks[0]!![1] as Stroke).highlighter)
        assertEquals("pdf", notes.pdf("id")!!.readText())
        notes.rename("id", "New name")
        assertEquals(listOf("New name" to "Example course"), notes.all().map { it.title to it.course })
        notes.move("id", null)
        assertNull(notes.find("id")!!.course)
        notes.move("id", "Other course")
        assertEquals(second.pages, notes.content("id")!!.pages)
        assertEquals("New name" to "Other course", notes.all().single().run { title to course })
        notes.delete("id")
        assertEquals(0, notes.all().size)
    }

    @Test fun `a newer file keeps what was written`() {
        val old = slides.on(2, listOf(stroke(1 to 1, 2 to 2))).addPage(0, Paper.PLAIN)
        val shorter = old.fit(listOf(0.7f, 0.7f))
        // The third page is gone, but not what was written on it.
        assertEquals(listOf(0, null, 1, null), shorter.pages.map { it.pdf })
        assertEquals(1, shorter.marks[2]!!.size)
        assertEquals(listOf(0, null, 1, 2, 3, 4), old.fit(List(5) { 0.7f }).pages.map { it.pdf })
    }

    @Test fun `puts the notes in a PDF that other apps read`() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        PDFBoxResourceLoader.init(context)
        val source = File("build/screens/notes-source.pdf").apply { parentFile!!.mkdirs() }
        PDDocument().use { document ->
            for (turn in listOf(0, 90, 180, 270)) document.addPage(PDPage(PDRectangle(20f, 30f, 480f, 270f)).apply {
                rotation = turn
                PDPageContentStream(document, this).use {
                    it.beginText()
                    it.setFont(PDType1Font.HELVETICA, 20f)
                    it.newLineAtOffset(200f, 150f)
                    it.showText("Page turned $turn")
                    it.endText()
                }
            })
            document.save(source)
        }
        // The same marks in the top left corner of each page, however it is turned.
        val marks = listOf(
            stroke(50 to 50, 250 to 50, color = 0xFFE11D2E.toInt(), size = 6f), stroke(50 to 50, 50 to 120, color = 0xFF1D4ED8.toInt(), size = 6f),
            stroke(60 to 160, 300 to 160, color = 0xFFFFE94A.toInt(), marker = true, size = 40f), Words("Typed é 🙂", 0xFF15803D.toInt(), 40f, 80f, 70f, 260f, 50f),
        )
        val content = NoteContent(listOf(9.0 / 16, 16.0 / 9, 9.0 / 16, 16.0 / 9).mapIndexed { i, ratio -> NotePage(i, i, ratio.toFloat()) }).let { start -> (0..3).fold(start) { all, page -> all.on(page, marks) } }.addPage(1, Paper.SQUARED)
        val target = File("build/screens/notes-export.pdf")
        NotePdf.write(context, content, source, target) { markPicture(it) { null } }
        PDDocument.load(target).use { assertEquals(listOf(0, 90, 0, 180, 270), it.pages.map { page -> page.rotation }) }
        NotePdf.write(context, NoteContent.blank().on(0, marks), null, File("build/screens/notes-blank.pdf")) { markPicture(it) { null } }

        val locked = folder.newFile("locked.pdf")
        PDDocument.load(source).use {
            it.protect(StandardProtectionPolicy("owner", "", AccessPermission().apply { setCanModify(false) }))
            it.save(locked)
        }
        assertTrue(runCatching { NotePdf.write(context, content, locked, target) { null } }.exceptionOrNull() is NotePdf.Protected)
    }

    @Test fun `makes a zip of the notes of a course`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        PDFBoxResourceLoader.init(context)
        val notes = Notes(folder.newFolder())
        fun pdf(name: String, locked: Boolean = false) = folder.newFile(name).also { file ->
            PDDocument().use {
                it.addPage(PDPage(PDRectangle(300f, 400f)))
                if (locked) it.protect(StandardProtectionPolicy("owner", "", AccessPermission().apply { setCanModify(false) }))
                it.save(file)
            }
        }
        val written = NoteContent(listOf(NotePage(0, 0, 4f / 3))).on(0, listOf(stroke(50 to 50, 250 to 50))).addPage(0, Paper.LINED)
        notes.save(Note("1", "Week 1/2", "Statics", Instant.now()), written, null, pdf("a.pdf"))
        notes.save(Note("2", "week 1/2", "Statics", Instant.now()), NoteContent.blank().on(0, listOf(Words("Hi", 0, 30f, 0f, 0f, 100f, 50f))), null, null)
        notes.save(Note("3", "Locked.pdf", "Statics", Instant.now()), written, null, pdf("b.pdf", locked = true))
        notes.save(Note("4", "Other", null, Instant.now()), NoteContent.blank(), null, null)
        notes.save(Note("5", "Broken", "Chemistry", Instant.now()), written, null, folder.newFile("c.pdf").apply { writeText("no pdf") })

        fun pages(zip: File) = java.util.zip.ZipFile(zip).use { file -> file.entries().toList().associate { entry -> entry.name to PDDocument.load(file.getInputStream(entry)).use { it.numberOfPages } } }
        val one = NoteExport.zip(context, notes, "Statics")
        assertEquals("Statics.zip", one.zip.name)
        val names = pages(one.zip)
        assertEquals(3, one.count)
        assertEquals(setOf("Locked.pdf"), names.keys.filter { it.startsWith("L") }.toSet())
        // Two names that Windows would take for the same one.
        assertEquals(1, names.keys.count { it.endsWith(" (2).pdf") })
        assertEquals(listOf(1, 1, 2), names.values.sorted())
        assertEquals(listOf("Locked.pdf"), one.plain)
        assertEquals("Protected files, so without your writing: Locked.pdf", NoteExport.message(one))

        val all = NoteExport.zip(context, notes, null)
        assertEquals(setOf("Statics", "No course"), pages(all.zip).keys.map { it.substringBefore('/') }.toSet())
        assertEquals(listOf("Broken"), all.missing)
        assertEquals(4, all.count)
    }

    @Test fun `saves by itself, also with the button of an older Samsung tablet`() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        fun settle() = repeat(20) { Thread.sleep(20); compose.waitForIdle() }
        androidx.test.core.app.ActivityScenario.launch<NotesActivity>(NotesActivity.intent(context, "test", "Note 1 Jan", "Example course")).use { scenario ->
            settle()
            val notes = NotesActivity.notes(context)
            assertNull(notes.find("test"))
            fun pen(actions: Triple<Int, Int, Int>, y: Float) {
                scenario.onActivity { activity ->
                    val down = time
                    fun send(action: Int, x: Float) {
                        val at = MotionEvent.PointerCoords().apply { this.x = x; this.y = y; pressure = 0.5f; size = 1f }
                        val pointer = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_STYLUS }
                        activity.dispatchTouchEvent(MotionEvent.obtain(down, time, action, 1, arrayOf(pointer), arrayOf(at), 0, 0, 1f, 1f, 1, 0, InputDevice.SOURCE_STYLUS, 0))
                        time += 8
                    }
                    send(actions.first, 400f)
                    for (x in 410..700 step 10) send(actions.second, x.toFloat())
                    send(actions.third, 700f)
                }
                settle()
            }
            val usual = Triple(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP)
            pen(usual, 500f)
            pen(usual, 700f)
            assertEquals("Note 1 Jan" to "Example course", notes.find("test")?.run { title to course })
            assertEquals(2, notes.content("test")!!.marks.values.single().size)
            pen(Triple(211, 213, 212), 500f)
            assertEquals(1, notes.content("test")!!.marks.values.single().size)
            notes.move("test", null)
        }
        // A note without a course gets one when its file is opened from there.
        androidx.test.core.app.ActivityScenario.launch<NotesActivity>(NotesActivity.intent(context, "test", "Note 1 Jan", "Example course")).use {
            settle()
            assertEquals("Example course", NotesActivity.notes(context).find("test")!!.course)
        }
    }

    @Test fun `a new note gets a name that says what it's about`() {
        assertEquals("Statics, 29 Dec", Note.title("Statics [B-KUL-T1ABC]", "29 Dec", emptySet()))
        assertEquals("Statics (part 2), 29 Dec (3)", Note.title("Statics (part 2)", "29 Dec", setOf("Statics (part 2), 29 Dec", "Statics (part 2), 29 Dec (2)")))
        assertEquals("Note, 29 Dec", Note.title(null, "29 Dec", emptySet()))
        assertEquals("Lecture 3", Note.title("Lecture_3_261229_152237.pdf"))
        val note = Note("id", "Statics, 29 Dec", "Statics", Instant.now(), auto = true)
        fun words(text: String, y: Float) = Words(text, 0, 30f, 0f, y, 100f, 50f)
        val content = NoteContent.blank().on(0, listOf(words("Second", 300f), words("Forces in a plane\nand more", 20f)))
        assertEquals("Forces in a plane", note.named(content).title)
        assertEquals("Statics, 29 Dec", note.named(NoteContent.blank()).title)
        assertEquals("Statics, 29 Dec", note.copy(auto = false).named(content).title)
        assertTrue(note.named(NoteContent.blank().on(0, listOf(words("word ".repeat(30), 0f)))).title.length <= 51)
    }

    @Test fun `makes notes of the PDFs that another app shares`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val resolver = org.robolectric.Shadows.shadowOf(context.contentResolver)
        fun uri(name: String, text: String) = android.net.Uri.parse("content://com.example.notes/$name").also { resolver.registerInputStream(it, text.byteInputStream()) }
        val before = NotesActivity.ratios
        NotesActivity.ratios = { if (it.readText() == "pdf") listOf(1.4f, 0.7f) else throw java.io.IOException("Not a PDF") }
        try {
            val own = android.net.Uri.parse("content://${context.packageName}.files/x.pdf").also { resolver.registerInputStream(it, "pdf".byteInputStream()) }
            val made = NotesActivity.import(context, listOf(uri("a", "pdf"), uri("b", "text"), own, android.net.Uri.parse("file:///etc/hosts")), "Statics")
            val notes = NotesActivity.notes(context)
            val note = notes.find(made.single().id)!!
            assertEquals("Statics", note.course)
            assertEquals("pdf", notes.pdf(note.id)!!.readText())
            assertEquals(listOf(1.4f, 0.7f), notes.content(note.id)!!.pages.map { it.ratio })
        } finally {
            NotesActivity.ratios = before
        }
    }
}
