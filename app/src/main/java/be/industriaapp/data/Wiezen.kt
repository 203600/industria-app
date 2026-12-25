package be.industriaapp.data

import be.industriaapp.t
import org.json.JSONArray
import org.json.JSONObject

/** How many play a bid: one or two against the others, or everyone who bid it for themselves. */
enum class Side { ALONE, PAIR, EACH }

/** The bids of kleurenwiezen. [levels] are the tricks that can be bid, when there is a choice. Wiezen.swift has the same rules. */
enum class Bid(val side: Side, val levels: List<Int> = emptyList()) {
    ASK(Side.PAIR, (8..13).toList()),
    SOLO(Side.ALONE, (5..8).toList()),
    ABONDANCE(Side.ALONE, (9..12).toList()),
    SMALL_MISERE(Side.EACH),
    PICCOLO(Side.EACH),
    MISERE(Side.EACH),
    OPEN_MISERE(Side.EACH),
    TROEL(Side.PAIR),
    SLIM(Side.ALONE);

    /** The points depend on how many tricks were won. */
    val countsTricks get() = this == ASK || this == SOLO

    val label get() = when (this) {
        ASK -> t("Ask and join", "Vraag en mee", "Demande et suit")
        SOLO -> t("Alone", "Alleen", "Seul")
        ABONDANCE -> t("Abondance", "Abondance", "Abondance")
        SMALL_MISERE -> t("Small misère", "Kleine miserie", "Petite misère")
        PICCOLO -> "Piccolo"
        MISERE -> t("Misère", "Miserie", "Misère")
        OPEN_MISERE -> t("Open misère", "Open miserie", "Misère étalée")
        TROEL -> "Troel"
        SLIM -> t("Solo slim", "Solo slim", "Solo chelem")
    }

    fun key(level: Int) = if (levels.isEmpty()) name else "$name$level"
}

/** One deal. [tricks] counts for asking, playing alone and troel. [won] holds the players who made any other bid. */
data class WiezenRound(
    val bid: Bid,
    val level: Int,
    val players: List<Int>,
    val tricks: Int = 0,
    val won: Set<Int> = emptySet(),
    val doubled: Boolean = false,
) {
    /** What each player gets. Together that is always zero. */
    fun score(points: Map<String, Int>): List<Int> {
        fun value(key: String) = points[key] ?: DEFAULTS.getValue(key)
        val total = IntArray(4)
        // `amount` is what every opponent pays, or gets when it is negative.
        fun pay(side: List<Int>, amount: Int) {
            val others = (0..3) - side.toSet()
            others.forEach { total[it] -= amount }
            side.forEach { total[it] += amount * others.size / side.size }
        }
        when {
            bid.countsTricks -> pay(
                players,
                if (tricks >= level) value(bid.key(tricks.coerceAtMost(bid.levels.last())))
                else -(value(bid.key(level)) + (level - tricks) * value("${bid.name}_SHORT")),
            )
            bid == Bid.TROEL -> pay(players, if (tricks == 13) value(TROEL_ALL) else if (tricks >= 8) value(bid.name) else -value(bid.name))
            else -> players.forEach { pay(listOf(it), value(bid.key(level)) * if (it in won) 1 else -1) }
        }
        return total.map { if (doubled) it * 2 else it }
    }

    companion object {
        const val TROEL_ALL = "TROEL_ALL"

        /** A common list of points. Every group has its own, so the student can change them. */
        val DEFAULTS = linkedMapOf(
            "ASK8" to 8, "ASK9" to 11, "ASK10" to 14, "ASK11" to 17, "ASK12" to 20, "ASK13" to 30, "ASK_SHORT" to 3,
            "SOLO5" to 3, "SOLO6" to 4, "SOLO7" to 5, "SOLO8" to 7, "SOLO_SHORT" to 1,
            "ABONDANCE9" to 10, "ABONDANCE10" to 15, "ABONDANCE11" to 20, "ABONDANCE12" to 30,
            "SMALL_MISERE" to 6, "PICCOLO" to 8, "MISERE" to 12, "OPEN_MISERE" to 24,
            "TROEL" to 16, TROEL_ALL to 30, "SLIM" to 60,
        )

        fun label(key: String): String {
            if (key == TROEL_ALL) return t("Troel, all 13 tricks", "Troel, alle 13 slagen", "Troel, les 13 plis")
            val bid = Bid.entries.first { b -> key == b.name || key == "${b.name}_SHORT" || b.levels.any { b.key(it) == key } }
            return when {
                key.endsWith("_SHORT") -> t("${bid.label}, per trick short", "${bid.label}, per slag te kort", "${bid.label}, par pli manquant")
                bid.levels.isEmpty() -> bid.label
                else -> "${bid.label} ${key.removePrefix(bid.name)}"
            }
        }
    }
}

/** A score sheet. [names] can hold empty names, which show as "Player 1". */
data class WiezenGame(
    val names: List<String> = List(4) { "" },
    val rounds: List<WiezenRound> = emptyList(),
    /** Only the points that the student changed. */
    val points: Map<String, Int> = emptyMap(),
) {
    fun name(player: Int) = names[player].ifBlank { t("Player ${player + 1}", "Speler ${player + 1}", "Joueur ${player + 1}") }

    val totals get() = rounds.map { it.score(points) }.fold(List(4) { 0 }) { sum, score -> sum.zip(score, Int::plus) }

    fun write(): String = JSONObject()
        .put("names", JSONArray(names))
        .put("points", JSONObject(points))
        .put("rounds", JSONArray(rounds.map {
            JSONObject().put("bid", it.bid.name).put("level", it.level).put("players", JSONArray(it.players))
                .put("tricks", it.tricks).put("won", JSONArray(it.won)).put("doubled", it.doubled)
        }))
        .toString()

    companion object {
        fun read(text: String?): WiezenGame = runCatching {
            val o = JSONObject(text!!)
            fun JSONArray.ints() = List(length()) { getInt(it) }
            val rounds = o.getJSONArray("rounds")
            val points = o.getJSONObject("points")
            WiezenGame(
                o.getJSONArray("names").let { n -> List(4) { n.getString(it) } },
                List(rounds.length()) { i ->
                    val r = rounds.getJSONObject(i)
                    WiezenRound(
                        Bid.valueOf(r.getString("bid")), r.getInt("level"), r.getJSONArray("players").ints(),
                        r.getInt("tricks"), r.getJSONArray("won").ints().toSet(), r.getBoolean("doubled"),
                    )
                },
                points.keys().asSequence().associateWith { points.getInt(it) },
            )
        }.getOrDefault(WiezenGame())
    }
}
