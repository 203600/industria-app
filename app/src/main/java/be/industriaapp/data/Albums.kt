package be.industriaapp.data

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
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
    fun on(page: IndustriaPage): List<PictureCard> = page.cards(::isAlbum)

    fun isAlbum(url: String) = url.startsWith(ALL) && url != ALL
}

data class Photo(val small: String, val large: String)

/** What [Album.next] reads: some photos, or an empty list after the last one. */
data class AlbumPart(val title: String, val photos: List<Photo>)

/** Reads a public photo album of Industria the way its web page does, a few photos at a time. */
class Album(private val url: String) {
    private var title = ""
    private var id = ""
    private var key = ""
    /** An album can have several sets of photos. */
    private var sets = emptyList<String>()
    private var page = 1

    suspend fun next(): AlbumPart = withContext(Dispatchers.IO) {
        if (id.isEmpty()) open()
        while (sets.isNotEmpty()) {
            val json = Jsoup.connect("${Albums.ALL}client/loadphotos/").data("cuk", key).data("cid", id).data("gs", sets.first()).data("page", "$page")
                .header("X-Requested-With", "XMLHttpRequest").ignoreContentType(true).timeout(20_000).execute().body()
            val (photos, last) = photos(json)
            if (last || photos.isEmpty()) {
                sets = sets.drop(1)
                page = 1
            } else {
                page++
            }
            if (photos.isNotEmpty()) return@withContext AlbumPart(title, photos)
        }
        AlbumPart(title, emptyList())
    }

    private fun open() {
        val html = Jsoup.connect(url).timeout(20_000).maxBodySize(0).execute().body()
        val album = parse(html) ?: throw IOException("Not a public album")
        title = album.title
        key = album.key
        sets = album.sets
        id = album.id
    }

    data class Info(val title: String, val id: String, val key: String, val sets: List<String>)

    companion object {
        fun parse(html: String): Info? {
            fun find(pattern: String) = Regex(pattern).find(html)?.groupValues?.get(1)
            val sets = find("""'allGalleries':\[(.*?)]""")?.let { list -> Regex("""'slug':'([^']+)'""").findAll(list).map { it.groupValues[1] }.toList() }
            return Info(
                Jsoup.parse(html).select("h1").first()?.text().orEmpty(),
                find("""'collectionId':(\d+)""") ?: return null, find("""'collectionUrlKey':'([^']+)'""") ?: return null, sets ?: return null,
            )
        }

        /** The photos in one answer of the site, and whether they are the last ones of their set. */
        fun photos(json: String): Pair<List<Photo>, Boolean> {
            val answer = JSONObject(json)
            val list = JSONArray(answer.getString("content"))
            val photos = List(list.length()) { list.getJSONObject(it) }.filter { it.has("pathMedium") && it.has("pathXxlarge") }
                .map { Photo("https:" + it.getString("pathMedium"), "https:" + it.getString("pathXxlarge")) }
            return photos to answer.optBoolean("isLastPage", true)
        }
    }
}
