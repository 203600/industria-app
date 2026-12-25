package be.industriaapp.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.io.File

/** One issue of Industria's T-magazine. */
data class Issue(val title: String, val cover: String, val pdf: String)

/** Magazine.swift reads the issues the same way. */
object Magazine {
    /** The issues on the T-magazine page of industria.be, the newest first as on the page. */
    fun issues(page: IndustriaPage): List<Issue> = page.blocks.flatMap(::issues)

    private fun issues(block: PageBlock): List<Issue> {
        val blocks = (block as? PageBlock.Group)?.blocks ?: return emptyList()
        val pdf = blocks.firstNotNullOfOrNull { (it as? PageBlock.Action)?.url?.takeIf { url -> url.endsWith(".pdf") } }
        val cover = blocks.firstNotNullOfOrNull { it as? PageBlock.Picture }
        val title = blocks.firstNotNullOfOrNull { it as? PageBlock.Heading }
        return if (pdf != null && cover != null && title != null) listOf(Issue(title.text, cover.url, pdf)) else blocks.flatMap(::issues)
    }

    /** Downloads [pdf] once, so that an issue also opens without a connection later. */
    suspend fun file(pdf: String, cache: File): File = withContext(Dispatchers.IO) {
        val folder = File(cache, "magazine").apply { mkdirs() }
        val file = File(folder, pdf.substringAfterLast('/').filter { it.isLetterOrDigit() || it in "-." })
        if (!file.exists()) {
            val part = File(folder, "${file.name}.part")
            val bytes = Jsoup.connect(pdf).ignoreContentType(true).maxBodySize(0).timeout(30_000).execute().bodyAsBytes()
            part.writeBytes(bytes)
            part.renameTo(file)
        }
        file
    }
}
