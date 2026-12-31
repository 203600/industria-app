package be.industriaapp.data

import be.industriaapp.Lang
import org.json.JSONArray
import org.json.JSONObject

/** A building in KU Leuven's campus guide. [code] is how KU Loket writes it, such as "MSI1". */
class Building(val number: String, val code: String, val name: String, val address: String)

/** A room as KU Loket writes it, such as "MSI1 - 00.20 (aula)". */
class Place(val text: String) {
    private val parts = SHAPE.find(text)?.destructured
    val number: String? = parts?.component2()
    val building: Building? = parts?.let { (code) -> BUILDINGS.find { it.code == code } }

    /** The room's own page in the campus guide, with its plan and photos. */
    val page: String? get() = building?.let { "https://www.kuleuven.be/kulag/${if (Lang.code == "nl") "nl" else "en"}/lokaal/${it.number}-${digits(number!!)}/onderwijs" }

    companion object {
        private val SHAPE = Regex("""^(\S+) - (\d\d\.\d\d(?:\.\d\d)?)(?![\d.])""")
        private val NUMBER = Regex("""(?<![\d.:])\d\d\.\d\d(?:\.\d\d)?(?![\d.:])""")
        private val ROOM_ID = Regex("""(?<!\d)(\d{3}-\d\d)-(\d{6})(?!\d)""")
        private const val BETWEEN = "; "

        /** Lines of number, code, name and address, taken from https://www.kuleuven.be/kulag. */
        private val BUILDINGS: List<Building> by lazy {
            Place::class.java.getResourceAsStream("/buildings.txt")!!.bufferedReader().readLines().filter { it.isNotBlank() }
                .map { line -> line.split('|').let { (number, code, name, address) -> Building(number, code, name, address) } }
        }

        fun all(location: String?): List<Place> = location?.split(BETWEEN)?.map(::Place).orEmpty()

        fun join(places: List<String>) = places.distinct().joinToString(BETWEEN).ifEmpty { null }

        /** The guide leaves the dots out and fills the number up to six digits: 00.20 is 000020. */
        private fun digits(number: String) = number.split('.').let { if (it.size == 2) "${it[0]}00${it[1]}" else it.joinToString("") }

        private fun dots(digits: String) = digits.chunked(2).let { (a, b, c) -> if (b == "00") "$a.$c" else "$a.$b.$c" }

        /**
         * A room in KU Loket's answer. KU Loket spreads a room over several fields, not always the same ones,
         * so this looks for the building and the number in all of them.
         */
        fun read(room: JSONObject): String? {
            val texts = texts(room)
            val name = room.text("roomName")
            val id = ROOM_ID.find(room.toString())?.destructured
            val number = (listOfNotNull(room.text("roomNumber")) + texts).firstNotNullOfOrNull { NUMBER.find(it)?.value } ?: id?.let { (_, digits) -> dots(digits) }
            val building = id?.let { (building) -> BUILDINGS.find { it.number == building } }
                ?: texts.firstNotNullOfOrNull { text -> BUILDINGS.find { it.number == text || it.code == text } }
                ?: texts.firstNotNullOfOrNull { text -> text.split(' ').first().let { code -> BUILDINGS.find { it.code == code } } }
            val code = building?.code ?: room.text("mnemonic")
            val address = listOfNotNull(room.text("buildingName"), room.text("street"), room.text("city")).takeIf { building == null }.orEmpty()
            val kind = name?.takeIf { it != number && it != code }
            val head = when {
                number == null && building == null -> return (listOfNotNull(name) + texts.filter { it != name }).joinToString(", ").ifEmpty { null }
                kind != null && number != null && number in kind -> if (code == null || code in kind) kind else "$code - $kind"
                else -> listOfNotNull(code, number).joinToString(" - ") + kind?.let { " ($it)" }.orEmpty()
            }
            return (listOf(head) + address.filter { it !in head }).joinToString(", ")
        }

        /** Everything readable in [value], without links, internal keys and dates. */
        private fun texts(value: Any?): List<String> = when (value) {
            is JSONObject -> value.keys().asSequence().filter { it != "__metadata" && it != "__deferred" }.toList().flatMap { texts(value.opt(it)) }
            is JSONArray -> List(value.length()) { value.opt(it) }.flatMap(::texts)
            is String -> listOf(value.trim()).filter { it.length in 2..80 && "://" !in it && !it.startsWith("/Date") && !Regex("""PT\d.*|[a-zA-Z]?\d{7,}|[0-9A-Fa-f-]{32,}""").matches(it) }
            else -> emptyList()
        }.distinct()

        private fun JSONObject.text(key: String) = if (isNull(key)) null else optString(key).trim().ifEmpty { null }
    }
}
