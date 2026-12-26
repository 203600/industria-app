package be.industriaapp.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** [origin] says who wrote it and when. Null for a song that the student added. */
data class Song(val title: String, val text: String, val origin: String? = null)

/**
 * The songs that come with the app, in assets/songs.json. Only add songs there that are no longer
 * under copyright: the writer died more than 70 years ago or nobody knows who it was.
 */
object Songs {
    fun shipped(context: Context): List<Song> = read(context.assets.open("songs.json").bufferedReader().use { it.readText() })

    fun read(json: String?): List<Song> = runCatching {
        val array = JSONArray(json!!)
        List(array.length()) { i -> array.getJSONObject(i).let { Song(it.getString("title"), it.getString("text"), it.optString("origin").ifEmpty { null }) } }
    }.getOrDefault(emptyList())

    fun write(songs: List<Song>): String =
        JSONArray(songs.map { JSONObject().put("title", it.title).put("text", it.text).putOpt("origin", it.origin) }).toString()
}
