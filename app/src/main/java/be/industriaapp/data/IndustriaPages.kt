package be.industriaapp.data

import be.industriaapp.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.io.File
import java.io.IOException
import java.net.URI

/** A part of a page on industria.be, in the order of the page. */
sealed interface PageBlock {
    data class Heading(val text: String, val large: Boolean) : PageBlock
    data class Paragraph(val html: String) : PageBlock

    /** [ratio] is width divided by height, when the page says so. */
    data class Picture(val url: String, val description: String, val ratio: Float?) : PageBlock
    data class Action(val label: String, val url: String) : PageBlock

    /** A card. For a [person] the picture is a portrait. */
    data class Group(val blocks: List<PageBlock>, val person: Boolean = false) : PageBlock

    /** A question or title that opens to show the rest. */
    data class Foldout(val title: String, val blocks: List<PageBlock>) : PageBlock
}

data class IndustriaPage(val title: String, val url: String, val blocks: List<PageBlock>)

/** Pages of industria.be, read from the site's public content feed and kept for use offline. */
class IndustriaPages(private val cache: File) {
    private val loaded = mutableMapOf<String, IndustriaPage>()

    suspend fun page(slug: String): IndustriaPage {
        loaded[slug]?.let { return it }
        val page = withContext(Dispatchers.IO) {
            val file = File(cache, "industria_${slug.filter { it.isLetterOrDigit() || it == '-' }}.json")
            val json = try {
                Jsoup.connect("$SITE/wp-json/wp/v2/pages").data("slug", slug).data("_fields", "title,link,content")
                    .ignoreContentType(true).maxBodySize(0).timeout(15_000).execute().body()
                    .also { if (JSONArray(it).length() > 0) file.writeText(it) }
            } catch (e: IOException) {
                if (file.exists()) file.readText() else throw e
            }
            parse(json) ?: throw IOException("No page $slug")
        }
        loaded[slug] = page
        return page
    }

    companion object {
        const val SITE = "https://industria.be"

        /** The name of the page that [url] points to, or null when it is not a page of industria.be. */
        fun slug(url: String): String? {
            val uri = runCatching { URI(url) }.getOrNull() ?: return null
            if (uri.scheme != "https" || uri.host?.removePrefix("www.") != "industria.be") return null
            val path = uri.path.orEmpty().trim('/').split('/')
            val name = path.last()
            return name.takeIf { path.first() !in notPages && it !in notPages && it.length > 2 && '.' !in it }
        }

        private val notPages = setOf("wp-content", "wp-json", "wp-admin", "activities", "crew", "rewards")

        fun parse(json: String): IndustriaPage? {
            val page = JSONArray(json).optJSONObject(0) ?: return null
            val body = Jsoup.parseBodyFragment(page.getJSONObject("content").getString("rendered"), SITE).body()
            body.select("script, style, svg, iframe, button, .fp-jump, .fp-toc, .industria-activities-carousel, .material-symbols-outlined").remove()
            val title = body.selectFirst("h1")?.text() ?: Jsoup.parse(page.getJSONObject("title").getString("rendered")).text()
            body.select("h1").remove()
            for (link in body.select("a")) {
                // Links to another place on the same page have no use here.
                if (link.attr("href").startsWith("#")) {
                    if (link.closest(".wp-block-button") != null) link.remove() else link.unwrap()
                } else {
                    link.attr("href", link.absUrl("href"))
                }
            }
            return IndustriaPage(title, page.getString("link"), blocks(body))
        }

        private const val CARDS = ".fp-card, .fp-step, .fp-vac, .fp-album, .fp-callout, .fp-it-card, .fp-linkcard, .fp-notice"
        private const val PEOPLE = ".fp-person, .fp-member"

        private fun blocks(parent: Element): List<PageBlock> = parent.children().flatMap(::block)

        private fun block(element: Element): List<PageBlock> = when {
            element.tagName() == "details" -> {
                val title = element.selectFirst("summary")
                title?.remove()
                listOf(PageBlock.Foldout(title?.text().orEmpty(), blocks(element)))
            }
            element.`is`(PEOPLE) -> group(element, person = true)
            element.`is`(CARDS) -> group(element, person = false)
            element.tagName() in setOf("h2", "h3", "h4", "h5") ->
                listOf(PageBlock.Heading(element.text(), element.tagName() == "h2")).filter { it.text.isNotBlank() }
            element.tagName() == "img" -> listOf(picture(element))
            element.tagName() == "p" -> {
                val link = element.children().singleOrNull()?.takeIf { it.tagName() == "a" && it.text() == element.text() }
                when {
                    element.text().isBlank() -> element.select("img").map(::picture)
                    // A small line above a heading, which only repeats it.
                    element.hasClass("fp-eyebrow") && element.closest(CARDS) == null -> emptyList()
                    // The number of a step in a list of steps.
                    element.hasClass("fp-num") -> listOf(PageBlock.Heading(t("Step ${element.text()}", "Stap ${element.text()}", "Étape ${element.text()}"), large = false))
                    link != null -> listOf(PageBlock.Action(link.text().removeSuffix("→").trim(), link.attr("href")))
                    else -> listOf(PageBlock.Paragraph(element.html()))
                }
            }
            element.tagName() == "ul" || element.tagName() == "ol" -> listOf(PageBlock.Paragraph(element.outerHtml()))
            element.tagName() == "table" -> element.select("tr").map { row ->
                PageBlock.Paragraph(row.children().joinToString(" · ") { it.html() })
            }
            element.tagName() == "a" ->
                if (element.text().isBlank()) blocks(element)
                else listOf(PageBlock.Action(element.text(), element.attr("href")))
            element.children().isEmpty() ->
                if (element.text().isBlank()) emptyList() else listOf(PageBlock.Paragraph(element.html()))
            else -> blocks(element)
        }

        private fun group(element: Element, person: Boolean) =
            blocks(element).let { if (it.isEmpty()) emptyList() else listOf(PageBlock.Group(it, person)) }

        private fun picture(image: Element): PageBlock.Picture {
            val width = image.attr("width").toFloatOrNull()
            val height = image.attr("height").toFloatOrNull()
            return PageBlock.Picture(
                image.absUrl("src"), image.attr("alt"),
                if (width != null && height != null && height > 0) width / height else null,
            )
        }
    }
}
