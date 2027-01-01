package be.industriaapp.data

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDateTime

/** Everything the app keeps on the phone, in app-private storage. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("industria", Context.MODE_PRIVATE)
    private val dir = context.filesDir

    /** Forgets everything, also in the files. */
    fun erase() {
        prefs.edit(commit = true) { clear() }
        dir.listFiles()?.forEach { it.deleteRecursively() }
    }

    var darkMode: Boolean
        get() = prefs.getBoolean("dark", false)
        set(value) = prefs.edit { putBoolean("dark", value) }

    /** False after the student removed the timetable, so that it does not come back by itself. */
    var autoTimetable: Boolean
        get() = prefs.getBoolean("autoTimetable", true)
        set(value) = prefs.edit { putBoolean("autoTimetable", value) }

    var savedIds: Set<Int>
        get() = prefs.getStringSet("saved", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        set(value) = prefs.edit { putStringSet("saved", value.map { it.toString() }.toSet()) }

    /** The academic year in which the student said to be a member, or 0. */
    var memberYear: Int
        get() = prefs.getInt("memberYear", 0)
        set(value) = prefs.edit { putInt("memberYear", value) }

    var settings: Settings
        get() = Settings.read(prefs.getString("settings", null))
        set(value) = prefs.edit { putString("settings", value.write()) }

    /** Reminders up to this time were shown. */
    var remindedUntil: LocalDateTime?
        get() = prefs.getString("remindedUntil", null)?.let(LocalDateTime::parse)
        set(value) = prefs.edit { putString("remindedUntil", value?.toString()) }

    /** Toledo's deadlines, kept only for the widget and the reminders. */
    var deadlines: List<CalendarEntry>
        get() = runCatching {
            val array = JSONArray(prefs.getString("deadlines", "[]"))
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                CalendarEntry(
                    o.getString("title"), LocalDateTime.parse(o.getString("start")), LocalDateTime.parse(o.getString("end")),
                    o.text("location"), CalendarSource.TOLEDO, o.getBoolean("allDay"),
                )
            }
        }.getOrDefault(emptyList())
        set(value) = prefs.edit {
            val list = value.map {
                JSONObject().put("title", it.title).put("start", it.start.toString()).put("end", it.end.toString())
                    .putOpt("location", it.location).put("allDay", it.allDay)
            }
            putString("deadlines", JSONArray(list).toString())
        }

    /** The numbers of Toledo's updates that the student saw or was told about. Null before the first time. */
    var toledoKnown: Set<String>?
        get() = prefs.getStringSet("toledoKnown", null)?.toSet()
        set(value) = prefs.edit { putStringSet("toledoKnown", value) }

    /** The app already asked to log in to Toledo again. */
    var toledoLoginAsked: Boolean
        get() = prefs.getBoolean("toledoLoginAsked", false)
        set(value) = prefs.edit { putBoolean("toledoLoginAsked", value) }

    /** Null when not logged in to Industria. */
    var signUps: Set<Int>?
        get() = prefs.getStringSet("signUps", null)?.mapNotNull { it.toIntOrNull() }?.toSet()
        set(value) = prefs.edit { putStringSet("signUps", value?.map { it.toString() }?.toSet()) }

    /** The academic year of the membership on the student's Industria account, or 0. */
    var accountYear: Int
        get() = prefs.getInt("accountYear", 0)
        set(value) = prefs.edit { putInt("accountYear", value) }

    /** The student may open the administration of Industria's site. */
    var admin: Boolean
        get() = prefs.getBoolean("admin", false)
        set(value) = prefs.edit { putBoolean("admin", value) }

    /** How the praesidium member's 3D figure looks, see Figure. Null without one. */
    var figure: String?
        get() = prefs.getString("figure", null)
        set(value) = prefs.edit { putString("figure", value) }

    /** Null when not logged in to Industria, or when the shifts were never read. */
    var shifts: MyShifts?
        get() = prefs.getString("shifts", null)?.let(MyShifts::read)
        set(value) = prefs.edit { putString("shifts", value?.write()) }

    /** What a widget shows, by the name of the widget. */
    fun widget(name: String): String? = prefs.getString("widget_$name", null)

    fun setWidget(name: String, info: String) = prefs.edit { putString("widget_$name", info) }

    var printCredit: PrintCredit?
        get() {
            val at = prefs.getString("printCreditAt", null) ?: return null
            return PrintCredit(prefs.getString("printCredit", null) ?: return null, LocalDateTime.parse(at))
        }
        set(value) = prefs.edit {
            putString("printCredit", value?.amount)
            putString("printCreditAt", value?.at?.toString())
        }

    /** From KU Loket. */
    var exams: List<Exam>
        get() = Exam.read(prefs.getString("exams", null))
        set(value) = prefs.edit { putString("exams", Exam.write(value)) }

    /** Has a new name since the app reads the whole place of an exam, so that it asks KU Loket again after the update. */
    var examsChecked: Instant?
        get() = prefs.getLong("examsChecked4", 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
        set(value) = prefs.edit { putLong("examsChecked4", value?.toEpochMilli() ?: 0) }

    /** Songs that the student added. */
    var songs: List<Song>
        get() = Songs.read(prefs.getString("songs", null))
        set(value) = prefs.edit { putString("songs", Songs.write(value)) }

    var circleRules: Map<Int, CircleRule>
        get() = CircleGame.read(prefs.getString("circleRules", null))
        set(value) = prefs.edit { putString("circleRules", CircleGame.write(value)) }

    var poepen: PoepenGame
        get() = PoepenGame.read(prefs.getString("poepen", null))
        set(value) = prefs.edit { putString("poepen", value.write()) }

    /** The most points in the running game. */
    var runBest: Int
        get() = prefs.getInt("runBest", 0)
        set(value) = prefs.edit { putInt("runBest", value) }

    /** The record of the 24-hour run, in tenths of a lap. */
    var runLaps: Int
        get() = prefs.getInt("runLaps", 0)
        set(value) = prefs.edit { putInt("runLaps", value) }

    /** The best time in milliseconds on each slope of the ski game. */
    var skiTimes: String
        get() = prefs.getString("skiTimes", null) ?: "{}"
        set(value) = prefs.edit { putString("skiTimes", value) }

    /** The figure that was last chosen for a game. */
    var character: Int
        get() = prefs.getInt("character", -1)
        set(value) = prefs.edit { putInt("character", value) }

    var wiezen: WiezenGame
        get() = WiezenGame.read(prefs.getString("wiezen", null))
        set(value) = prefs.edit { putString("wiezen", value.write()) }

    /** The version of the app that last loaded everything. */
    var refreshedBy: Long
        get() = prefs.getLong("refreshedBy", 0)
        set(value) = prefs.edit { putLong("refreshedBy", value) }

    var eventsUpdated: Instant?
        get() = prefs.getLong("eventsUpdated", 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
        set(value) = prefs.edit { putLong("eventsUpdated", value?.toEpochMilli() ?: 0) }

    fun link(source: CalendarSource): String? = prefs.getString("link_$source", null)

    fun setLink(source: CalendarSource, url: String?) {
        prefs.edit { putString("link_$source", url) }
        if (url == null) feedFile(source).delete()
    }

    fun feed(source: CalendarSource): String? = feedFile(source).takeIf { it.exists() }?.readText()

    fun setFeed(source: CalendarSource, ics: String) = feedFile(source).writeText(ics)

    private fun feedFile(source: CalendarSource) = File(dir, "calendar_$source.ics")

    private val personalFile get() = File(dir, "personal.json")

    /** What the student put in the agenda. */
    var personal: List<PersonalItem>
        get() = if (personalFile.exists()) PersonalItem.read(personalFile.readText()) else emptyList()
        set(value) {
            // Written next to the old file first, so that a crash never loses the student's items.
            val next = File(dir, "personal.json.new")
            next.writeText(PersonalItem.write(value))
            next.renameTo(personalFile)
        }

    private val eventsFile get() = File(dir, "events.json")

    /** Null before the first successful refresh, or when the file cannot be read. */
    fun events(): List<IndustriaEvent>? = runCatching {
        val array = JSONArray(eventsFile.readText())
        List(array.length()) { i ->
            val o = array.getJSONObject(i)
            IndustriaEvent(
                id = o.getInt("id"),
                title = o.getString("title"),
                start = LocalDateTime.parse(o.getString("start")),
                end = o.text("end")?.let(LocalDateTime::parse),
                location = o.text("location"),
                description = o.text("description").orEmpty(),
                imageUrl = o.text("image"),
            )
        }
    }.getOrNull()

    fun setEvents(events: List<IndustriaEvent>) {
        val array = JSONArray()
        events.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id).put("title", it.title).put("start", it.start.toString())
                    .putOpt("end", it.end?.toString()).putOpt("location", it.location)
                    .put("description", it.description).putOpt("image", it.imageUrl),
            )
        }
        eventsFile.writeText(array.toString())
    }

    private fun JSONObject.text(key: String) = if (isNull(key)) null else getString(key)
}
