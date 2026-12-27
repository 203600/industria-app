package be.industriaapp.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.io.IOException

/** A line of Recup's price list. Without a [price] it is a heading, such as "Gin". */
data class RecupPrice(val name: String, val price: String?)

/** One tab of the price list, with the name Recup gives it. */
data class RecupPriceGroup(val title: String, val lines: List<RecupPrice>)

/** Recup's price list, read from their site. */
object RecupPrices {
    private val price = Regex("""€\s*(\d+(?:[.,]\d{1,2})?)""")

    suspend fun load(): List<RecupPriceGroup> = withContext(Dispatchers.IO) {
        parse(Jsoup.parse(Kept.page(RecupList.PRICES) { Jsoup.connect(RecupList.PRICES).timeout(20_000).get().outerHtml() }, RecupList.PRICES)).ifEmpty { throw IOException("The price list could not be read") }
    }

    fun parse(page: Document): List<RecupPriceGroup> {
        val titles = page.select(".sppb-nav a[data-toggle=sppb-tab]").associate { it.attr("href").removePrefix("#") to it.text().trim() }
        return page.select(".sppb-tab-pane").mapNotNull { pane ->
            val lines = lines(pane.select("p"))
            titles[pane.id()]?.takeIf { lines.any { line -> line.price != null } }?.let { RecupPriceGroup(it, lines) }
        }
    }

    /** Sometimes a price stands on its own line, above the drink it belongs to. */
    private fun lines(paragraphs: List<Element>): List<RecupPrice> {
        val lines = mutableListOf<RecupPrice>()
        var above: String? = null
        paragraphs.flatMap { text(it).split('\n') }.forEach { line ->
            val found = price.find(line)?.let { "€" + it.groupValues[1] }
            val name = line.substringBefore('€').replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()
            if (name.isEmpty()) {
                if (found != null) above = found
            } else {
                lines += RecupPrice(name, found ?: above)
                above = null
            }
        }
        return lines
    }

    private fun text(paragraph: Element) = buildString {
        paragraph.traverse { node, _ ->
            if (node is TextNode) append(node.wholeText.replace('\n', ' ')) else if (node is Element && node.tagName() == "br") append('\n')
        }
    }
}
