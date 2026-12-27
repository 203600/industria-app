package be.industriaapp.data

import org.json.JSONArray
import org.json.JSONObject

/** The parts of Home, in their first order. */
enum class HomeSection { ACTIVITIES, SHORTCUTS, EXAMS, TODAY, MAGAZINE, RECUP, ALMA, LIBRARY, PHOTOS }

/** What the student chose in the app's settings. */
data class Settings(
    /** "nl", "fr", "en", or null to follow the phone. */
    val language: String? = null,
    /** Minutes before the start that a reminder comes, for each kind that has reminders. */
    val reminders: Map<PlanKind, Int> = emptyMap(),
    val home: List<HomeSection> = HomeSection.entries,
    val hidden: Set<HomeSection> = emptySet(),
    val almaRestaurant: String = "groep-t",
    val favouriteDishes: Set<String> = emptySet(),
    /** The library to show on Home. */
    val favouriteLibrary: String? = null,
    /** The calendars on the phone that the agenda shows too. */
    val phoneCalendars: Set<Long> = emptySet(),
    /** False until the student has seen or skipped the walkthrough. */
    val toured: Boolean = true,
    /** The build of the last update that the student didn't want to hear about any more. */
    val skippedUpdate: Int = 0,
    /** Notifications for what is new on Toledo. */
    val toledoNews: Boolean = false,
    /** Saves the files of all courses by itself. */
    val toledoSave: Boolean = true,
    val toledoSaveMobile: Boolean = true,
    /** Keeps videos too. They only download by themselves on Wi-Fi. */
    val toledoSaveVideos: Boolean = false,
    /** The space for files from Toledo in GB, or 0 for no limit. */
    val toledoSpace: Int = 10,
) {
    fun isFavourite(dish: Dish) = key(dish) in favouriteDishes

    fun toggleFavourite(dish: Dish) =
        copy(favouriteDishes = key(dish).let { if (it in favouriteDishes) favouriteDishes - it else favouriteDishes + it })

    /** Moves [section] one place up or down. */
    fun move(section: HomeSection, by: Int): Settings {
        val from = home.indexOf(section)
        val to = (from + by).coerceIn(home.indices)
        return copy(home = home.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun write(): String = JSONObject()
        .putOpt("language", language)
        .put("reminders", JSONObject(reminders.mapKeys { it.key.name }))
        .put("home", JSONArray(home.map { it.name })).put("hidden", JSONArray(hidden.map { it.name }))
        .putOpt("favouriteLibrary", favouriteLibrary)
        .put("toured", toured)
        .put("skippedUpdate", skippedUpdate)
        .put("toledoNews", toledoNews)
        .put("toledoSave", toledoSave).put("toledoSaveMobile", toledoSaveMobile).put("toledoSaveVideos", toledoSaveVideos).put("toledoSpace", toledoSpace)
        .put("phoneCalendars", JSONArray(phoneCalendars))
        .put("almaRestaurant", almaRestaurant).put("favouriteDishes", JSONArray(favouriteDishes))
        .toString()

    companion object {
        private fun key(dish: Dish) = dish.name.trim().lowercase()

        fun read(json: String?): Settings = runCatching {
            val o = JSONObject(json!!)
            fun list(key: String) = o.optJSONArray(key)?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()
            fun sections(key: String) = list(key).mapNotNull { name -> HomeSection.entries.find { it.name == name } }
            val reminders = o.getJSONObject("reminders")
            val home = sections("home")
            Settings(
                language = o.optString("language").ifEmpty { null },
                reminders = PlanKind.entries.filter { reminders.has(it.name) }.associateWith { reminders.getInt(it.name) },
                home = HomeSection.entries.fold(home) { all, section ->
                    // A part that a newer version added goes after the one that it follows by default.
                    if (section in all) all else all.toMutableList().apply { add(all.indexOf(HomeSection.entries.getOrNull(section.ordinal - 1)) + 1, section) }
                }, hidden = sections("hidden").toSet(),
                almaRestaurant = o.getString("almaRestaurant"), favouriteDishes = list("favouriteDishes").toSet(),
                favouriteLibrary = o.optString("favouriteLibrary").ifEmpty { null },
                phoneCalendars = o.optJSONArray("phoneCalendars")?.let { a -> List(a.length()) { a.getLong(it) } }.orEmpty().toSet(),
                toured = o.optBoolean("toured"),
                skippedUpdate = o.optInt("skippedUpdate"),
                toledoNews = o.optBoolean("toledoNews"),
                toledoSave = o.optBoolean("toledoSave", true), toledoSaveMobile = o.optBoolean("toledoSaveMobile", true), toledoSaveVideos = o.optBoolean("toledoSaveVideos"), toledoSpace = o.optInt("toledoSpace", 10),
            )
        }.getOrDefault(Settings(toured = false))
    }
}
