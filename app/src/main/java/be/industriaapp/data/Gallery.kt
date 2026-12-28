package be.industriaapp.data

import be.industriaapp.t
import org.json.JSONException
import org.json.JSONObject

/**
 * The lesson recordings of a course, which KU Leuven keeps at Kaltura. Blackboard only links to their list, so
 * [be.industriaapp.GalleryReader] opens that page and `gallery.js` reads it.
 */
object Gallery {
    const val SITE = "https://kaltura-kaf.edu.kuleuven.cloud"

    /** Blackboard's place for the gallery, the same in every course. This passes the student's login on to Kaltura. */
    fun url(courseId: String) =
        "${Toledo.SITE}/webapps/blackboard/execute/blti/launchPlacement?blti_placement_id=_83_1&course_id=$courseId&from_ultra=true"

    /** The recordings in what `gallery.js` found, or null when that isn't an answer. */
    fun recordings(answer: String): List<ContentItem>? = try {
        val items = JSONObject(answer).getJSONArray("items")
        (0 until items.length()).map { items.getJSONObject(it) }.map {
            val url = Archive.player(it.getString("id"))
            val title = it.optString("title").ifBlank { t("Lesson recording", "Lesopname", "Enregistrement de cours") }
            ContentItem(url, title, "", ContentKind.LINK, url, length = it.optString("length").removePrefix("0").ifBlank { null })
        }
    } catch (_: JSONException) {
        null
    }

    /** True while the page has more recordings to load. */
    fun hasMore(answer: String) = runCatching { JSONObject(answer).optBoolean("more") }.getOrDefault(false)

    private val entry = Regex("""kaltura[^"'\s]*?(?:/entryid/|entry_id[=/]|/media/(?:[^"'\s?#]*/)?)([01]_[a-z0-9]{8})(?![a-z0-9])""", RegexOption.IGNORE_CASE)

    /** The player for the recording that a link or its settings lead to. */
    fun player(link: String): String? = entry.find(link.replace("\\/", "/"))?.let { Archive.player(it.groupValues[1]) }

    fun picture(recording: String) = "https://cfvod.kaltura.com/p/2375821/sp/237582100/thumbnail/entry_id/$recording/width/480"
}
