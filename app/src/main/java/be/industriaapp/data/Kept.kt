package be.industriaapp.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Instant

/**
 * What the student opened, kept in the app's own storage so that it also opens without internet or while a site
 * is down. Videos are large, so they only stay when the student wants [videos].
 */
class Kept(private val folder: File, private val spare: Long = SPARE, private val videos: () -> Boolean = { false }, private val limit: () -> Long = { LIMIT }) {
    private val texts = File(folder, "texts")
    private val files = File(folder, "files")

    fun text(url: String): String? = File(texts, name(url)).takeIf { it.exists() }?.readText()

    /** When the text of [url] was last read from the site. */
    fun date(url: String): Instant? = File(texts, name(url)).takeIf { it.exists() }?.let { Instant.ofEpochMilli(it.lastModified()) }

    /** Without room on the phone, the app works on without keeping it. */
    fun keep(url: String, text: String) {
        texts.mkdirs()
        // A file that's only half written would replace a good one.
        val part = try {
            File.createTempFile("text", ".part", texts)
        } catch (_: IOException) {
            return
        }
        val written = try {
            part.writeText(text)
            true
        } catch (_: IOException) {
            false
        }
        if (!written || !part.renameTo(File(texts, name(url)))) part.delete()
    }

    /** The file that was downloaded from [url]. */
    fun file(url: String): File? = whole(url)?.also { it.parentFile?.setLastModified(System.currentTimeMillis()) }

    /** Moves a downloaded [file] here, or leaves it where it is when it doesn't belong here. */
    fun keep(url: String, file: File): File {
        if (isVideo(file.name) && !videos() || file.length() > limit() / 4) return file
        val place = File(files, name(url))
        place.mkdirs()
        val part = File(place, "${file.name}.part")
        try {
            // Moving a video takes no extra space.
            if (!file.renameTo(part)) file.copyTo(part, overwrite = true)
        } catch (_: IOException) {
            part.delete()
            return file
        }
        place.listFiles()?.filter { it != part }?.forEach { it.delete() }
        val target = File(place, file.name)
        if (!part.renameTo(target)) return part
        file.delete()
        place.setLastModified(System.currentTimeMillis())
        makeRoom(place)
        return target
    }

    /** When the file from [url] was downloaded. */
    fun fileDate(url: String): Instant? = whole(url)?.let { Instant.ofEpochMilli(it.lastModified()) }

    fun fileName(url: String): String? = whole(url)?.name

    private fun whole(url: String) = File(files, name(url)).listFiles()?.firstOrNull { !it.name.endsWith(".part") }

    /** How many bytes can be added, so that the phone itself doesn't run out of space either. */
    fun room(): Long {
        folder.mkdirs()
        return minOf(limit() - size(), folder.usableSpace - spare)
    }

    /** The size of the largest file that fits now. */
    fun largest(): Long = minOf(room(), limit() / 4)

    fun removeVideos() {
        val held = held()
        for (place in files.listFiles().orEmpty().filter { it.name !in held }) if (place.listFiles().orEmpty().any { isVideo(it.name) }) place.deleteRecursively()
    }

    /** Keeps to the space that the student chose. The files that weren't opened for the longest time go first. */
    fun makeRoom(newest: File? = null) {
        var room = room()
        if (room >= 0) return
        val held = held()
        for (old in files.listFiles().orEmpty().filter { it != newest && it.name !in held }.sortedBy { it.lastModified() }) {
            if (room >= 0) return
            room += old.walk().filter { it.isFile }.sumOf { it.length() }
            old.deleteRecursively()
        }
    }

    /** Never makes room by removing the files from [urls], because they can't be downloaded again. [group] is what they belong to. */
    @Synchronized
    fun hold(group: String, urls: Collection<String>) = keep(HELD, holds().put(group, JSONArray(urls.map(::name))).toString())

    fun holds(group: String) = holds().has(group)

    /** The files of [group] are like any other again. */
    @Synchronized
    fun release(group: String) {
        val all = holds()
        if (all.remove(group) != null) keep(HELD, all.toString())
    }

    fun remove(url: String) {
        File(texts, name(url)).delete()
        File(files, name(url)).deleteRecursively()
    }

    private fun holds() = text(HELD)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()

    private fun held(): Set<String> = holds().let { all -> all.keys().asSequence().flatMap { group -> all.getJSONArray(group).let { list -> List(list.length(), list::getString) } }.toSet() }

    fun size(): Long = folder.walk().filter { it.isFile }.sumOf { it.length() }

    fun clear() = folder.deleteRecursively()

    companion object {
        private const val LIMIT = 100_000_000L
        private const val HELD = "held files"
        private const val SPARE = 1_000_000_000L
        private val videoTypes = setOf("mp4", "m4v", "mov", "avi", "mkv", "webm", "wmv", "flv", "mpg", "mpeg", "3gp", "ogv")

        /** For pages that anyone can read. Set when the app starts. */
        @Volatile var public: Kept? = null

        fun isVideo(name: String) = name.substringAfterLast('.', "").lowercase() in videoTypes

        private fun name(url: String) = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(40)

        /** The page at [url] as [load] reads it, or as it was the last time when that fails. */
        inline fun page(url: String, load: () -> String): String = try {
            load().also { public?.keep(url, it) }
        } catch (e: IOException) {
            public?.text(url) ?: throw e
        }
    }
}
