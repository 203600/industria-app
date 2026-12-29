package be.industriaapp.data

import android.content.Context
import android.graphics.Bitmap
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.graphics.blend.BlendMode
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.io.IOException

/** Puts what the student wrote on the pages of a PDF, so that other apps show it too. */
object NotePdf {
    /** The file is protected: its maker doesn't allow changes. */
    class Protected : IOException("Protected file")

    fun write(context: Context, content: NoteContent, pdf: File?, target: File, picture: (Mark) -> Bitmap?) {
        PDFBoxResourceLoader.init(context)
        PDDocument().use { result ->
            (if (pdf == null) null else load(pdf)).use { source ->
                if (source != null && source.isEncrypted) throw Protected()
                val document = source ?: result
                val originals = source?.pages?.toList().orEmpty()
                var last: PDPage? = null
                for (about in content.pages) {
                    val page = about.pdf?.let { originals.getOrNull(it) } ?: PDPage(PDRectangle(A4_WIDTH, A4_WIDTH * about.ratio)).also {
                        val before = last
                        when {
                            before != null -> document.pages.insertAfter(it, before)
                            originals.isNotEmpty() -> document.pages.insertBefore(it, originals[0])
                            else -> document.addPage(it)
                        }
                    }
                    draw(document, page, about, content.marks[about.id].orEmpty(), picture)
                    last = page
                }
                target.parentFile?.mkdirs()
                document.save(target)
            }
        }
    }

    private fun load(pdf: File) = try {
        PDDocument.load(pdf, MemoryUsageSetting.setupMixed(30_000_000))
    } catch (_: InvalidPasswordException) {
        throw Protected()
    } catch (_: LinkageError) {
        // Some kinds of protection need a library that isn't in the app.
        throw Protected()
    }

    private fun draw(document: PDDocument, page: PDPage, about: NotePage, marks: List<Mark>, picture: (Mark) -> Bitmap?) {
        val paper = if (about.pdf == null) PaperLines.of(about) else emptyList()
        if (marks.isEmpty() && paper.isEmpty()) return
        val box = page.cropBox
        val turn = ((page.rotation % 360) + 360) % 360
        val scale = (if (turn % 180 == 0) box.width else box.height) / PAGE_WIDTH
        fun x(x: Float, y: Float) = when (turn) {
            90 -> box.lowerLeftX + y * scale
            180 -> box.upperRightX - x * scale
            270 -> box.upperRightX - y * scale
            else -> box.lowerLeftX + x * scale
        }
        fun y(x: Float, y: Float) = when (turn) {
            90 -> box.lowerLeftY + x * scale
            180 -> box.lowerLeftY + y * scale
            270 -> box.upperRightY - x * scale
            else -> box.upperRightY - y * scale
        }
        PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true).use { out ->
            fun color(argb: Int) = out.setStrokingColor((argb shr 16 and 255) / 255f, (argb shr 8 and 255) / 255f, (argb and 255) / 255f)
            if (paper.isNotEmpty()) {
                color(PaperLines.COLOR)
                out.setLineWidth(PaperLines.THICKNESS * scale)
                for ((from, to) in paper) {
                    out.moveTo(x(from.x, from.y), y(from.x, from.y))
                    out.lineTo(x(to.x, to.y), y(to.x, to.y))
                }
                out.stroke()
            }
            out.setLineCapStyle(1)
            out.setLineJoinStyle(1)
            for (stroke in marks) {
                if (stroke !is Stroke) {
                    // Typed text goes in as a picture too, so that every letter and emoji looks the same everywhere.
                    val image = picture(stroke)?.let { LosslessFactory.createFromImage(document, it) } ?: continue
                    val at = stroke.area
                    val ox = x(at.left, at.bottom)
                    val oy = y(at.left, at.bottom)
                    out.drawImage(image, Matrix(x(at.right, at.bottom) - ox, y(at.right, at.bottom) - oy, x(at.left, at.top) - ox, y(at.left, at.top) - oy, ox, oy))
                    continue
                }
                val p = stroke.smooth
                out.saveGraphicsState()
                color(stroke.color)
                if (stroke.highlighter) {
                    out.setGraphicsStateParameters(PDExtendedGraphicsState().apply { blendMode = BlendMode.MULTIPLY })
                    // As one line, or the places where two parts meet would be darker.
                    out.setLineWidth(p[2] * scale)
                    out.moveTo(x(p[0], p[1]), y(p[0], p[1]))
                    for (i in 0 until p.size / 3) out.lineTo(x(p[i * 3], p[i * 3 + 1]), y(p[i * 3], p[i * 3 + 1]))
                    out.stroke()
                } else for (i in 0 until p.size / 3) {
                    val j = maxOf(i - 1, 0)
                    out.setLineWidth(p[i * 3 + 2] * scale)
                    out.moveTo(x(p[j * 3], p[j * 3 + 1]), y(p[j * 3], p[j * 3 + 1]))
                    out.lineTo(x(p[i * 3], p[i * 3 + 1]), y(p[i * 3], p[i * 3 + 1]))
                    out.stroke()
                }
                out.restoreGraphicsState()
            }
        }
    }

    private const val A4_WIDTH = 595f
}

/** The lines on an empty page. */
object PaperLines {
    const val COLOR = 0xFFC9D6E6.toInt()
    const val THICKNESS = 1f
    private const val SPACE = 40f

    fun of(page: NotePage): List<Pair<Spot, Spot>> {
        val height = page.ratio * PAGE_WIDTH
        fun steps(from: Float, to: Float) = generateSequence(from) { it + SPACE }.takeWhile { it < to }.toList()
        return when (page.paper) {
            Paper.LINED -> steps(2 * SPACE, height).map { Spot(0f, it) to Spot(PAGE_WIDTH, it) }
            Paper.SQUARED -> steps(SPACE, height).map { Spot(0f, it) to Spot(PAGE_WIDTH, it) } + steps(SPACE, PAGE_WIDTH).map { Spot(it, 0f) to Spot(it, height) }
            Paper.DOTTED -> steps(SPACE, height).flatMap { y -> steps(SPACE, PAGE_WIDTH).map { Spot(it - 1.2f, y) to Spot(it + 1.2f, y) } }
            Paper.PLAIN -> emptyList()
        }
    }
}
