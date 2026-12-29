package be.industriaapp

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.InputDevice
import android.view.MotionEvent
import android.widget.Toast
import androidx.annotation.VisibleForTesting
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import be.industriaapp.data.Note
import be.industriaapp.data.NoteContent
import be.industriaapp.data.NotePdf
import be.industriaapp.data.Notes
import be.industriaapp.data.PAGE_WIDTH
import be.industriaapp.data.Picture
import be.industriaapp.data.Store
import be.industriaapp.data.Toledo
import be.industriaapp.ui.Actions
import be.industriaapp.ui.IndustriaTheme
import be.industriaapp.ui.Loaded
import be.industriaapp.ui.NoteArt
import be.industriaapp.ui.NoteScreen
import be.industriaapp.ui.NoteState
import be.industriaapp.ui.NoteTools
import be.industriaapp.ui.PdfPages
import be.industriaapp.ui.markPicture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.UUID

/** Writing on a course file or on empty pages. In its own window, so that it fits next to another app. */
class NotesActivity : ComponentActivity() {
    private class Open(val note: Note, val state: NoteState, val pages: PdfPages?, val pdf: File?, val newer: File?, val saved: NoteContent?)

    private val notes by lazy { notes(this) }
    private var pages: PdfPages? = null
    private var penButton = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        Lang.use(store.settings.language)
        enableEdgeToEdge()
        val id = intent.getStringExtra(ID) ?: return finish()
        val tools = NoteTools(getSharedPreferences("note-tools", MODE_PRIVATE))
        setContent {
            IndustriaTheme(store.darkMode) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        var version by remember { mutableStateOf(0) }
                        Loaded(id, version, load = { open(id) }) { open -> Screen(open, tools) { version++ } }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Screen(open: Open, tools: NoteTools, onReload: () -> Unit) {
        val pictures = remember(open) { mutableStateMapOf<String, Bitmap>() }
        var added by remember { mutableStateOf<Picture?>(null) }
        var note by remember(open) { mutableStateOf(open.note) }
        val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) lifecycleScope.launch {
                try {
                    val (name, bitmap) = withContext(Dispatchers.IO) { keepPicture(note.id, uri) }
                    pictures[name] = bitmap
                    val width = if (bitmap.width >= bitmap.height) PAGE_WIDTH / 2 else PAGE_WIDTH / 3
                    added = Picture(name, 0f, 0f, width, width * bitmap.height / bitmap.width)
                } catch (_: Exception) {
                    tell(t("Couldn't add this picture", "Kon deze foto niet toevoegen", "Impossible d'ajouter cette image"))
                }
            }
        }
        LaunchedEffect(open) {
            var saved = open.saved
            snapshotFlow { open.state.content to note }.collect { (content, about) ->
                // Opening a file doesn't make it a note yet.
                if (content === (saved ?: open.state.start) && about == open.note) return@collect
                val before = saved
                saved = content
                // It goes on when the student closes the note right after writing.
                saving.launch {
                    try {
                        notes.save(about, content, before, open.pdf)
                    } catch (_: IOException) {
                        withContext(Dispatchers.Main) { tell(t("Couldn't save your notes. Is your tablet full?", "Kon je notities niet bewaren. Is je tablet vol?", "Impossible d'enregistrer tes notes. Ta tablette est-elle pleine ?")) }
                    }
                }
            }
        }
        LaunchedEffect(open.state.content) {
            note = note.named(open.state.content)
            open.state.content.marks.values.flatten().filterIsInstance<Picture>().map { it.name }.distinct().filter { it !in pictures }.forEach { name ->
                withContext(Dispatchers.IO) { BitmapFactory.decodeFile(notes.picture(note.id, name).path) }?.let { pictures[name] = it }
            }
        }
        val art = remember(open) { NoteArt { page, width, part -> open.pages!!.draw(page, width, part) } }
        NoteScreen(
            note.title, open.state, tools, art, onBack = ::finish,
            onShare = { export(open, note, pictures) { Actions.sharePdf(this, it) } },
            onSamsungNotes = { export(open, note, pictures) { Actions.sharePdf(this, it, Actions.SAMSUNG_NOTES) } }.takeIf { Actions.hasSamsungNotes(this) },
            onPicture = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            picture = pictures::get, added = added, onAdded = { added = null },
            onNewer = open.newer?.let { newer -> { useNewer(open, note, newer, onReload) } },
            button = { penButton }, onRename = { note = note.copy(title = it, auto = false) },
        )
    }

    private suspend fun open(id: String): Open = withContext(Dispatchers.IO) {
        // Everything that was written before has to be there.
        settle()
        val given = intent.getStringExtra(FILE)?.let(::File)?.takeIf { it.exists() }
        val kept = notes.pdf(id)
        val pdf = kept ?: given
        pages?.close()
        pages = pdf?.let(::PdfPages)
        val content = notes.content(id)
        // Notes from before the app knew the course of every file.
        intent.getStringExtra(COURSE)?.let { course -> if (notes.find(id)?.course == null) notes.move(id, course) }
        val note = notes.find(id) ?: Note(id, intent.getStringExtra(TITLE).orEmpty(), intent.getStringExtra(COURSE), Instant.now(), auto = intent.getBooleanExtra(AUTO, false))
        val newer = given?.takeIf { kept != null && (it.length() != kept.length() || !same(it, kept)) }
        Open(note, NoteState(content ?: pages?.let { NoteContent.of(it.ratios()) } ?: NoteContent.blank()), pages, pdf, newer, content)
    }

    private fun same(a: File, b: File) = a.inputStream().buffered().use { x ->
        b.inputStream().buffered().use { y -> generateSequence { x.read() to y.read() }.takeWhile { (p, q) -> p == q }.any { it.first < 0 } }
    }

    private fun useNewer(open: Open, note: Note, newer: File, onDone: () -> Unit) {
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val pages = PdfPages(newer)
                    val content = open.state.content.fit(pages.ratios())
                    pages.close()
                    saving.launch {
                        notes.replacePdf(note.id, newer)
                        notes.save(note, content, open.state.content)
                    }.join()
                }
                onDone()
            } catch (_: Exception) {
                tell(t("Couldn't open the new file", "Kon het nieuwe bestand niet openen", "Impossible d'ouvrir le nouveau fichier"))
            }
        }
    }

    private fun keepPicture(id: String, uri: Uri): Pair<String, Bitmap> {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
            val smaller = maxOf(1f, maxOf(info.size.width, info.size.height) / LARGEST)
            decoder.setTargetSize((info.size.width / smaller).toInt().coerceAtLeast(1), (info.size.height / smaller).toInt().coerceAtLeast(1))
            // So that it can also go in a PDF.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        } else {
            val whole = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) } ?: throw IOException("Not a picture")
            val smaller = maxOf(1f, maxOf(whole.width, whole.height) / LARGEST)
            Bitmap.createScaledBitmap(whole, (whole.width / smaller).toInt().coerceAtLeast(1), (whole.height / smaller).toInt().coerceAtLeast(1), true)
        }
        val name = "picture-${UUID.randomUUID()}"
        val file = notes.picture(id, name)
        file.parentFile?.mkdirs()
        file.outputStream().use { if (!bitmap.compress(if (bitmap.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it)) throw IOException("Couldn't keep the picture") }
        return name to bitmap
    }

    private fun export(open: Open, note: Note, pictures: Map<String, Bitmap>, use: (File) -> Boolean) {
        val content = open.state.content
        val shown = pictures.toMap()
        lifecycleScope.launch {
            val folder = File(cacheDir, "downloads/note-${note.id}")
            val name = Toledo.safeName(note.title.removeSuffix(".pdf").ifBlank { "Note" }) + ".pdf"
            try {
                val file = withContext(Dispatchers.IO) {
                    folder.deleteRecursively()
                    folder.mkdirs()
                    val target = File(folder, name)
                    val plain = content.marks.values.all { it.isEmpty() } && content.pages.all { it.pdf != null }
                    if (plain && open.pdf != null) open.pdf.copyTo(target) else {
                        NotePdf.write(this@NotesActivity, content, open.pdf, target) { markPicture(it, shown::get) }
                        target
                    }
                }
                if (!use(file)) tell(t("No app on this tablet can take this file", "Geen app op deze tablet kan dit bestand ontvangen", "Aucune appli sur cette tablette ne peut recevoir ce fichier"))
            } catch (_: NotePdf.Protected) {
                tell(t("This file is protected, so your notes can't be added to it", "Dit bestand is beveiligd, dus je notities kunnen er niet in", "Ce fichier est protégé, tes notes ne peuvent pas y être ajoutées"))
            } catch (_: Exception) {
                tell(t("Couldn't make the PDF", "Kon de PDF niet maken", "Impossible de créer le PDF"))
            }
        }
    }

    /**
     * With the button on the S Pen held, older Samsung tablets give touches a number of their own instead of
     * Android's. Chromium has the same list, in SPenSupport.java.
     */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val plain = when (event.actionMasked) {
            211 -> MotionEvent.ACTION_DOWN
            212 -> MotionEvent.ACTION_UP
            213 -> MotionEvent.ACTION_MOVE
            214 -> MotionEvent.ACTION_CANCEL
            else -> null
        }
        if (plain != null) {
            event.action = plain
            penButton = true
        } else if (event.actionMasked == MotionEvent.ACTION_DOWN) penButton = false
        return super.dispatchTouchEvent(event)
    }

    override fun onDestroy() {
        super.onDestroy()
        pages?.close()
    }

    private fun tell(message: String) = Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()

    companion object {
        private const val ID = "id"
        private const val FILE = "file"
        private const val TITLE = "title"
        private const val COURSE = "course"
        private const val AUTO = "auto"
        private const val LARGEST = 1600f
        private val saving = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

        /** Waits until everything that was written is saved. */
        suspend fun settle() = saving.launch {}.join()

        fun notes(context: Context) = Notes(File(context.filesDir, "notes"))

        fun intent(context: Context, id: String, title: String, course: String?, file: File? = null, auto: Boolean = false) =
            Intent(context, NotesActivity::class.java).putExtra(ID, id).putExtra(TITLE, title).putExtra(COURSE, course).putExtra(FILE, file?.path).putExtra(AUTO, auto)

        /** Notes are for a tablet, or a phone with a pen. */
        fun fits(context: Context) = context.resources.configuration.smallestScreenWidthDp >= 600 ||
            InputDevice.getDeviceIds().any { InputDevice.getDevice(it)?.supportsSource(InputDevice.SOURCE_STYLUS) == true }

        /** Makes a note of each PDF, such as those that Samsung Notes shares. Leaves out what isn't a PDF that opens. */
        suspend fun import(context: Context, files: List<Uri>, course: String?): List<Note> = withContext(Dispatchers.IO) {
            val folder = File(context.cacheDir, "downloads/import").apply { mkdirs() }
            files.mapNotNull { uri ->
                // Another app could otherwise point to the app's own files.
                if (uri.scheme != "content" || uri.authority.orEmpty().substringAfter('@').startsWith(context.packageName)) return@mapNotNull null
                val copy = File(folder, "${UUID.randomUUID()}.pdf")
                try {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
                    (context.contentResolver.openInputStream(uri) ?: return@mapNotNull null).use { input -> copy.outputStream().use { input.copyTo(it) } }
                    val content = NoteContent.of(ratios(copy).ifEmpty { return@mapNotNull null })
                    Note(Notes.newId(), Note.title(name.orEmpty()), course, Instant.now()).also { notes(context).save(it, content, null, copy) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                } finally {
                    copy.delete()
                }
            }
        }

        /** The shapes of the pages of a PDF. Tests replace it, because they can't open one. */
        @VisibleForTesting var ratios: suspend (File) -> List<Float> = { file -> PdfPages(file).let { pages -> try { pages.ratios() } finally { pages.close() } } }

        /** Whether the app can show this file. Some are damaged or have a password. */
        suspend fun opens(file: File) = withContext(Dispatchers.IO) {
            try {
                PdfPages(file).run { close(); count > 0 }
            } catch (_: Exception) {
                false
            }
        }
    }
}
