package be.industriaapp.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * The courses that Toledo no longer gives the student, such as those of last year. Their files can't be
 * downloaded again, so [kept] holds on to them. The list is in [kept] too, so it goes when the student logs out.
 */
class OldCourses(private val kept: Kept) {
    /** Remembers every course that the student had, also the [current] ones, which can be gone the next time. */
    fun remember(current: List<Course>, before: List<Course> = emptyList()) {
        write((current + before + read()).distinctBy { it.id })
        // Toledo can have some of them again.
        current.forEach { kept.release(it.id) }
    }

    fun without(current: List<Course>): List<Course> {
        val now = current.map { it.id }.toSet()
        return read().filter { it.id !in now }
    }

    fun forget(id: String) {
        write(read().filter { it.id != id })
        kept.release(id)
    }

    private fun read(): List<Course> = kept.text(LIST)?.let { text ->
        runCatching {
            val list = JSONArray(text)
            List(list.length()) { list.getJSONObject(it) }.map {
                Course(it.getString("id"), it.getString("name"), it.getString("code"), it.getBoolean("community"), it.optLong("opened").takeIf { time -> time > 0 }?.let(Instant::ofEpochMilli))
            }
        }.getOrNull()
    }.orEmpty()

    private fun write(courses: List<Course>) = kept.keep(
        LIST,
        JSONArray(courses.map { JSONObject().put("id", it.id).put("name", it.name).put("code", it.code).put("community", it.community).put("opened", it.lastOpened?.toEpochMilli() ?: 0) }).toString(),
    )

    private companion object {
        const val LIST = "all courses"
    }
}
