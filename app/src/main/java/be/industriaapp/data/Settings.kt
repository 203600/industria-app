package be.industriaapp.data

import org.json.JSONArray
import org.json.JSONObject

/** The parts of Home, in their first order. */
enum class HomeSection { ACTIVITIES, SHORTCUTS, TODAY, MAGAZINE, RECUP, ALMA, LIBRARY, PHOTOS }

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
                // Parts that a newer version added go at the end.
                home = home + (HomeSection.entries - home.toSet()), hidden = sections("hidden").toSet(),
                almaRestaurant = o.getString("almaRestaurant"), favouriteDishes = list("favouriteDishes").toSet(),
                favouriteLibrary = o.optString("favouriteLibrary").ifEmpty { null },
            )
        }.getOrDefault(Settings())
    }
}
