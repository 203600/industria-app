package be.industriaapp.data

import org.jsoup.Jsoup

/** A card on a page of industria.be that has a picture, a title and a link, such as a photo album. */
data class PictureCard(val title: String, val picture: String, val url: String, val text: String?)

/** The cards with a link that [matches], in the order of the page. Albums.swift reads them the same way. */
fun IndustriaPage.cards(matches: (String) -> Boolean): List<PictureCard> = blocks.flatMap { cards(it, matches) }

private fun cards(block: PageBlock, matches: (String) -> Boolean): List<PictureCard> {
    val blocks = (block as? PageBlock.Group)?.blocks ?: return emptyList()
    val url = blocks.firstNotNullOfOrNull { (it as? PageBlock.Action)?.url?.takeIf(matches) }
    val picture = blocks.firstNotNullOfOrNull { it as? PageBlock.Picture }
    val title = blocks.firstNotNullOfOrNull { it as? PageBlock.Heading }
    val text = blocks.firstNotNullOfOrNull { it as? PageBlock.Paragraph }?.let { Jsoup.parse(it.html).text() }
    return if (url != null && picture != null && title != null) listOf(PictureCard(title.text, picture.url, url, text)) else blocks.flatMap { cards(it, matches) }
}

object Albums {
    const val ALL = "https://media.industria.be/"

    /** The photo albums on the media page of industria.be, the newest first as on the page. */
    fun on(page: IndustriaPage): List<PictureCard> = page.cards { it.startsWith(ALL) && it != ALL }
}
