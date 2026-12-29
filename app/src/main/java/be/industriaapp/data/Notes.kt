package be.industriaapp.data

import be.industriaapp.t
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

/** What an empty page looks like. */
enum class Paper { LINED, SQUARED, DOTTED, PLAIN }

/** A page of a note: page [pdf] of its file, or an empty page. [ratio] is its height for a width of 1. */
data class NotePage(val id: Int, val pdf: Int?, val ratio: Float, val paper: Paper = Paper.LINED)

/** Everything on the pages. It never changes itself, so an earlier one can be put back. */
data class NoteContent(val pages: List<NotePage>, val marks: Map<Int, List<Mark>> = emptyMap()) {
    /** An empty page of the same shape, after page number [index]. */
    fun addPage(index: Int, paper: Paper): NoteContent {
        val page = NotePage((pages.maxOfOrNull { it.id } ?: -1) + 1, null, pages.getOrNull(index)?.ratio ?: A4, paper)
        return copy(pages = pages.take(index + 1) + page + pages.drop(index + 1))
    }

    fun removePage(index: Int) = copy(pages = pages - pages[index], marks = marks - pages[index].id)

    fun on(page: Int, marks: List<Mark>) = copy(marks = this.marks + (page to marks))

    /** For a newer version of the file, whose pages have these [ratios]. What was written stays on its page. */
    fun fit(ratios: List<Float>): NoteContent {
        val known = pages.mapNotNull { it.pdf }.toSet()
        var next = (pages.maxOfOrNull { it.id } ?: -1) + 1
        val kept = pages.mapNotNull {
            when {
                it.pdf == null -> it
                it.pdf < ratios.size -> it.copy(ratio = ratios[it.pdf])
                marks[it.id].isNullOrEmpty() -> null
                else -> it.copy(pdf = null)
            }
        }
        return copy(pages = kept + ratios.indices.filter { it !in known }.map { NotePage(next++, it, ratios[it]) })
    }

    companion object {
        const val A4 = 1.414f
        fun blank() = NoteContent(listOf(NotePage(0, null, A4)))
        fun of(ratios: List<Float>) = NoteContent(ratios.mapIndexed { i, ratio -> NotePage(i, i, ratio) })
    }
}

/** With [auto], the app made up the title, so it can still follow what the student types. */
data class Note(val id: String, val title: String, val course: String?, val changed: Instant, val auto: Boolean = false) {
    /** Takes its title from the first text in [content], for a note that the student didn't name. */
    fun named(content: NoteContent): Note {
        if (!auto) return this
        val first = content.pages.firstNotNullOfOrNull { page -> content.marks[page.id].orEmpty().filterIsInstance<Words>().filter { it.text.isNotBlank() }.minByOrNull { it.y } } ?: return this
        val line = first.text.trim().lineSequence().first().trim()
        return copy(title = if (line.length <= LONGEST) line else line.take(LONGEST).substringBeforeLast(' ') + "…")
    }

    companion object {
        private const val LONGEST = 50

        /** A name for a new note about [subject], such as "Statics, 29 Dec". */
        fun title(subject: String?, day: String, taken: Set<String>): String {
            // Toledo puts codes behind the names of some courses.
            val plain = subject?.replace(Regex("""\s*[\[(][A-Z0-9\-_:.]+[\])]$"""), "")?.trim()?.ifEmpty { null } ?: t("Note", "Notitie", "Note")
            val name = "$plain, $day"
            return if (name !in taken) name else generateSequence(2) { it + 1 }.map { "$name ($it)" }.first { it !in taken }
        }

        /** The name of a note that comes from the file [name]. Samsung Notes puts the date and time at the end. */
        fun title(name: String) = name.removeSuffix(".pdf").removeSuffix(".PDF").replace(Regex("""_\d{6}_\d{6}$"""), "").replace('_', ' ').trim().ifEmpty { t("Note", "Notitie", "Note") }
    }
}

/** The student's notes, each in a folder of its own. They aren't on Toledo, so logging out there leaves them. */
class Notes(private val folder: File) {
    fun all(): List<Note> = folder.listFiles().orEmpty().mapNotNull { find(it.name) }.sortedByDescending { it.changed }

    fun find(id: String): Note? {
        val about = File(File(folder, id), ABOUT)
        val json = read(about) ?: return null
        return Note(id, json.optString("title"), json.optString("course").ifEmpty { null }, Instant.ofEpochMilli(about.lastModified()), json.optBoolean("auto"))
    }

    /** The file that the note was written on. */
    fun pdf(id: String): File? = File(File(folder, id), PDF).takeIf { it.exists() }

    fun content(id: String): NoteContent? {
        val pages = read(File(File(folder, id), ABOUT))?.optJSONArray("pages") ?: return null
        val list = (0 until pages.length()).map { pages.getJSONObject(it) }.map { NotePage(it.getInt("id"), if (it.has("pdf")) it.getInt("pdf") else null, it.getDouble("ratio").toFloat(), Paper.valueOf(it.getString("paper"))) }
        return NoteContent(list, list.associate { it.id to marks(File(File(folder, id), "page-${it.id}.json")) }.filterValues { it.isNotEmpty() })
    }

    /** Saves the pages that differ from [before]. The first time, it also keeps a copy of the [pdf]. */
    fun save(note: Note, content: NoteContent, before: NoteContent?, pdf: File? = null) {
        val place = File(folder, note.id)
        if (!place.isDirectory && !place.mkdirs()) throw IOException("Couldn't make the note")
        if (pdf != null && pdf(note.id) == null) replacePdf(note.id, pdf)
        for (page in content.pages) {
            val now = content.marks[page.id].orEmpty()
            if (before == null || now !== before.marks[page.id].orEmpty()) write(File(place, "page-${page.id}.json"), json(now).toString())
        }
        write(File(place, ABOUT), JSONObject().put("title", note.title).put("course", note.course.orEmpty()).put("auto", note.auto).put("pages", JSONArray(content.pages.map {
            JSONObject().put("id", it.id).put("ratio", it.ratio.toDouble()).put("paper", it.paper.name).apply { if (it.pdf != null) put("pdf", it.pdf) }
        })).toString())
        changes.update { it + 1 }
    }

    fun replacePdf(id: String, pdf: File) {
        val part = File(File(folder, id), "$PDF.part")
        pdf.copyTo(part, overwrite = true)
        if (!part.renameTo(File(File(folder, id), PDF))) throw IOException("Couldn't keep the file")
    }

    /** The place for a picture. Pictures stay until the note is deleted, because undo can bring them back. */
    fun picture(id: String, name: String) = File(File(folder, id), name)

    fun rename(id: String, title: String) = edit(id) { put("title", title).put("auto", false) }

    fun move(id: String, course: String?) = edit(id) { put("course", course.orEmpty()) }

    private fun edit(id: String, change: JSONObject.() -> Unit) {
        val about = File(File(folder, id), ABOUT)
        val changed = about.lastModified()
        write(about, (read(about) ?: return).apply(change).toString())
        about.setLastModified(changed)
        changes.update { it + 1 }
    }

    fun delete(id: String) {
        File(folder, id).deleteRecursively()
        changes.update { it + 1 }
    }

    /** A file that's only half written would replace a good one. */
    private fun write(file: File, text: String) {
        val part = File(file.path + ".part")
        part.writeText(text)
        if (!part.renameTo(file)) throw IOException("Couldn't save the note")
    }

    private fun read(file: File): JSONObject? = try {
        if (file.exists()) JSONObject(file.readText()) else null
    } catch (_: JSONException) {
        null
    }

    private fun json(marks: List<Mark>) = JSONArray(marks.map { mark ->
        when (mark) {
            is Stroke -> JSONObject().put("color", mark.color).put("points", JSONArray(mark.points.map { Math.round(it * 10) })).apply { if (mark.highlighter) put("highlighter", true) }
            is Words -> JSONObject().put("text", mark.text).put("color", mark.color).put("size", mark.size.toDouble()).place(mark.area)
            is Picture -> JSONObject().put("picture", mark.name).place(mark.area)
        }
    })

    private fun JSONObject.place(at: Area) = put("x", at.left.toDouble()).put("y", at.top.toDouble()).put("width", at.width.toDouble()).put("height", at.height.toDouble())

    private fun marks(file: File): List<Mark> = if (!file.exists()) emptyList() else {
        val json = JSONArray(file.readText())
        (0 until json.length()).map { json.getJSONObject(it) }.map { mark ->
            fun number(name: String) = mark.getDouble(name).toFloat()
            when {
                mark.has("text") -> Words(mark.getString("text"), mark.getInt("color"), number("size"), number("x"), number("y"), number("width"), number("height"))
                mark.has("picture") -> Picture(mark.getString("picture"), number("x"), number("y"), number("width"), number("height"))
                else -> {
                    val points = mark.getJSONArray("points")
                    Stroke(mark.getInt("color"), mark.optBoolean("highlighter"), FloatArray(points.length()) { points.getInt(it) / 10f })
                }
            }
        }
    }

    companion object {
        /** Goes up with every change, so that lists of notes can follow. */
        val changes = MutableStateFlow(0)

        private const val ABOUT = "note.json"
        private const val PDF = "file.pdf"

        fun newId() = UUID.randomUUID().toString()

        /** The same file on Toledo always gives the same note. */
        fun idOf(url: String) = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(40)
    }
}
