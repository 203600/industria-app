package be.industriaapp

import android.content.Context
import android.graphics.BitmapFactory
import be.industriaapp.data.Note
import be.industriaapp.data.NotePdf
import be.industriaapp.data.Notes
import be.industriaapp.data.Toledo
import be.industriaapp.ui.markPicture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** A zip with a PDF of every note. */
object NoteExport {
    /** [plain] are the notes on a protected file, which are in it without what the student wrote. [missing] didn't work at all. */
    class Result(val zip: File, val count: Int, val plain: List<String>, val missing: List<String>)

    /** The notes of one [course], or all of them with a folder per course. */
    suspend fun zip(context: Context, notes: Notes, course: String?): Result = withContext(Dispatchers.IO) {
        NotesActivity.settle()
        val folder = File(context.cacheDir, "downloads/export").apply { deleteRecursively(); mkdirs() }
        val zip = File(folder, name(course ?: t("My notes", "Mijn notities", "Mes notes de cours")) + ".zip")
        val taken = mutableSetOf<String>()
        val plain = mutableListOf<String>()
        val missing = mutableListOf<String>()
        val page = File(folder, "note.pdf")
        ZipOutputStream(zip.outputStream().buffered()).use { out ->
            for (note in notes.all().filter { course == null || it.course == course }) {
                ensureActive()
                try {
                    if (!write(context, notes, note, page)) plain += note.title
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    missing += note.title
                    continue
                }
                val place = (if (course == null) name(note.course ?: t("No course", "Geen vak", "Aucun cours")) + "/" else "") + name(note.title.removeSuffix(".pdf"))
                // Windows sees no difference between capitals and small letters.
                val path = generateSequence(1) { it + 1 }.map { if (it == 1) place else "$place ($it)" }.first { taken.add(it.lowercase()) }
                out.putNextEntry(ZipEntry("$path.pdf").apply { time = note.changed.toEpochMilli() })
                page.inputStream().use { it.copyTo(out) }
                out.closeEntry()
            }
        }
        page.delete()
        Result(zip, taken.size, plain, missing)
    }

    private fun name(title: String) = Toledo.safeName(title.ifBlank { "Note" })

    /** Gives false when only the file itself is in it, because its maker doesn't allow changes. */
    private fun write(context: Context, notes: Notes, note: Note, target: File): Boolean {
        val content = notes.content(note.id) ?: throw IOException("The note is gone")
        val pdf = notes.pdf(note.id)
        val empty = content.marks.values.all { it.isEmpty() } && content.pages.all { it.pdf != null }
        if (!empty || pdf == null) try {
            NotePdf.write(context, content, pdf, target) { mark -> markPicture(mark) { BitmapFactory.decodeFile(notes.picture(note.id, it).path) } }
            return true
        } catch (_: NotePdf.Protected) {
            // The student still gets the file.
        }
        pdf!!.copyTo(target, overwrite = true)
        return empty
    }

    fun message(result: Result): String? = listOfNotNull(
        result.plain.takeIf { it.isNotEmpty() }?.joinToString(", ")?.let { t("Protected files, so without your writing: $it", "Beveiligde bestanden, dus zonder wat je schreef: $it", "Fichiers protégés, donc sans ce que tu as écrit : $it") },
        result.missing.takeIf { it.isNotEmpty() }?.joinToString(", ")?.let { t("Not in the zip: $it", "Niet in de zip: $it", "Pas dans le zip : $it") },
    ).joinToString("\n").ifEmpty { null }
}
