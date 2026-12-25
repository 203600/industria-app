package be.industriaapp.data

import be.industriaapp.t
import org.json.JSONArray
import org.json.JSONObject

/** How many play a bid: one or two against the others, or everyone who bid it for themselves. */
enum class Side { ALONE, PAIR, EACH }

/** Kleurenwiezen, where the bids name a suit and more tricks, or plain wiezen with the turned-up card. */
enum class WiezenKind {
    COLOUR, PLAIN;

    val label get() = if (this == COLOUR) t("Kleurenwiezen", "Kleurenwiezen", "À la couleur") else t("Plain wiezen", "Gewoon wiezen", "Classique")
}

/** The bids. [levels] are the tricks that can be bid, when there is a choice. Wiezen.swift has the same rules. */
enum class Bid(val side: Side, private val colourLevels: List<Int> = emptyList()) {
    ASK(Side.PAIR, (8..13).toList()),
    SOLO(Side.ALONE, (5..8).toList()),
    ABONDANCE(Side.ALONE, (9..12).toList()),
    SMALL_MISERE(Side.EACH),
    PICCOLO(Side.EACH),
    MISERE(Side.EACH),
    OPEN_MISERE(Side.EACH),
    TROEL(Side.PAIR),
    SOLO_13(Side.ALONE),
    SLIM(Side.ALONE);

    fun levels(kind: WiezenKind) = if (kind == WiezenKind.COLOUR || this == ABONDANCE) colourLevels else emptyList()

    /** The points depend on how many tricks were won. */
    fun countsTricks(kind: WiezenKind) = this == ASK || this == SOLO || (this == TROEL && kind == WiezenKind.PLAIN)

    /** The fewest tricks that make the bid. */
    fun minimum(kind: WiezenKind) = levels(kind).firstOrNull() ?: if (this == SOLO) 5 else 8

    val label get() = when (this) {
        ASK -> t("Ask and join", "Vraag en mee", "Demande et suit")
        SOLO -> t("Alone", "Alleen", "Seul")
        ABONDANCE -> t("Abondance", "Abondance", "Abondance")
        SMALL_MISERE -> t("Small misère", "Kleine miserie", "Petite misère")
        PICCOLO -> "Piccolo"
        MISERE -> t("Misère", "Miserie", "Misère")
        OPEN_MISERE -> t("Open misère", "Open miserie", "Misère étalée")
        TROEL -> "Troel"
        SOLO_13 -> "Solo"
        SLIM -> t("Solo slim", "Solo slim", "Solo chelem")
    }

    /** The name of the points for this bid. */
    fun key(kind: WiezenKind, level: Int) = (if (kind == WiezenKind.PLAIN) PLAIN else "") + name + if (levels(kind).isEmpty()) "" else "$level"

    companion object {
        const val PLAIN = "PLAIN_"

        fun of(kind: WiezenKind) = entries.filter { it !in if (kind == WiezenKind.PLAIN) setOf(SMALL_MISERE, PICCOLO) else setOf(SOLO_13) }
    }
}

/** One deal. [tricks] counts for asking, playing alone and troel. [won] holds the players who made any other bid. */
data class WiezenRound(
    val bid: Bid,
    val level: Int,
    val players: List<Int>,
    val tricks: Int = 0,
    val won: Set<Int> = emptySet(),
    val doubled: Boolean = false,
    val kind: WiezenKind = WiezenKind.COLOUR,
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
            kind == WiezenKind.PLAIN && bid.countsTricks(kind) -> {
                val key = bid.key(kind, 0)
                val extra = tricks - bid.minimum(kind)
                pay(players, when {
                    extra < 0 -> -(value("${key}_FAILED") - extra * value("${key}_SHORT"))
                    tricks == 13 && bid.side == Side.PAIR -> value("${key}_ALL")
                    else -> value(key) + extra * value("${key}_OVER")
                })
            }
            bid.countsTricks(kind) -> pay(
                players,
                if (tricks >= level) value(bid.key(kind, tricks.coerceAtMost(bid.levels(kind).last())))
                else -(value(bid.key(kind, level)) + (level - tricks) * value("${bid.name}_SHORT")),
            )
            bid == Bid.TROEL -> pay(players, if (tricks == 13) value(TROEL_ALL) else if (tricks >= 8) value(bid.name) else -value(bid.name))
            else -> players.forEach { pay(listOf(it), value(bid.key(kind, level)) * if (it in won) 1 else -1) }
        }
        return total.map { if (doubled) it * 2 else it }
    }

    companion object {
        const val TROEL_ALL = "TROEL_ALL"

        /**
         * Common lists of points. Every group has its own, so the student can change them. Those for
         * kleurenwiezen are from pagat.com, those for plain wiezen from Stay & Play's rules, per opponent.
         */
        val DEFAULTS = linkedMapOf(
            "ASK8" to 8, "ASK9" to 11, "ASK10" to 14, "ASK11" to 17, "ASK12" to 20, "ASK13" to 30, "ASK_SHORT" to 3,
            "SOLO5" to 3, "SOLO6" to 4, "SOLO7" to 5, "SOLO8" to 7, "SOLO_SHORT" to 1,
            "ABONDANCE9" to 10, "ABONDANCE10" to 15, "ABONDANCE11" to 20, "ABONDANCE12" to 30,
            "SMALL_MISERE" to 6, "PICCOLO" to 8, "MISERE" to 12, "OPEN_MISERE" to 24,
            "TROEL" to 16, TROEL_ALL to 30, "SLIM" to 60,
            "PLAIN_ASK" to 2, "PLAIN_ASK_OVER" to 1, "PLAIN_ASK_ALL" to 14, "PLAIN_ASK_FAILED" to 4, "PLAIN_ASK_SHORT" to 2,
            "PLAIN_SOLO" to 2, "PLAIN_SOLO_OVER" to 1, "PLAIN_SOLO_FAILED" to 2, "PLAIN_SOLO_SHORT" to 2,
            "PLAIN_TROEL" to 4, "PLAIN_TROEL_OVER" to 2, "PLAIN_TROEL_ALL" to 28, "PLAIN_TROEL_FAILED" to 8, "PLAIN_TROEL_SHORT" to 4,
            "PLAIN_ABONDANCE9" to 5, "PLAIN_ABONDANCE10" to 6, "PLAIN_ABONDANCE11" to 8, "PLAIN_ABONDANCE12" to 9,
            "PLAIN_MISERE" to 7, "PLAIN_OPEN_MISERE" to 14, "PLAIN_SOLO_13" to 25, "PLAIN_SLIM" to 30,
        )

        fun keys(kind: WiezenKind) = DEFAULTS.keys.filter { it.startsWith(Bid.PLAIN) == (kind == WiezenKind.PLAIN) }

        fun label(key: String): String {
            val kind = if (key.startsWith(Bid.PLAIN)) WiezenKind.PLAIN else WiezenKind.COLOUR
            Bid.of(kind).forEach { bid ->
                val levels = bid.levels(kind)
                if (levels.isEmpty() && bid.key(kind, 0) == key) return bid.label
                levels.find { bid.key(kind, it) == key }?.let { return "${bid.label} $it" }
            }
            val (name, part) = key.removePrefix(Bid.PLAIN).split("_", limit = 2)
            return Bid.valueOf(name).label + when (part) {
                "ALL" -> t(", all 13 tricks", ", alle 13 slagen", ", les 13 plis")
                "OVER" -> t(", per extra trick", ", per overslag", ", par pli en plus")
                "FAILED" -> t(", failed", ", niet gehaald", ", raté")
                else -> t(", per trick short", ", per slag te kort", ", par pli manquant")
            }
        }
    }
}

/** The score sheets of both kinds of wiezen, with the same players. [names] can hold empty names, which show as "Player 1". */
data class WiezenGame(
    val names: List<String> = List(4) { "" },
    val rounds: List<WiezenRound> = emptyList(),
    /** Only the points that the student changed. */
    val points: Map<String, Int> = emptyMap(),
    /** The kind on screen. */
    val kind: WiezenKind = WiezenKind.COLOUR,
) {
    /** The rounds of the kind on screen. */
    val shown get() = rounds.filter { it.kind == kind }

    fun name(player: Int) = names[player].ifBlank { t("Player ${player + 1}", "Speler ${player + 1}", "Joueur ${player + 1}") }

    val totals get() = shown.map { it.score(points) }.fold(List(4) { 0 }) { sum, score -> sum.zip(score, Int::plus) }

    fun write(): String = JSONObject()
        .put("names", JSONArray(names))
        .put("points", JSONObject(points))
        .put("kind", kind.name)
        .put("rounds", JSONArray(rounds.map {
            JSONObject().put("bid", it.bid.name).put("level", it.level).put("players", JSONArray(it.players))
                .put("tricks", it.tricks).put("won", JSONArray(it.won)).put("doubled", it.doubled).put("kind", it.kind.name)
        }))
        .toString()

    companion object {
        fun read(text: String?): WiezenGame = runCatching {
            val o = JSONObject(text!!)
            // Version 0.18.0 had only kleurenwiezen and wrote no kind.
            fun JSONObject.kind() = WiezenKind.valueOf(optString("kind", WiezenKind.COLOUR.name))
            fun JSONArray.ints() = List(length()) { getInt(it) }
            val rounds = o.getJSONArray("rounds")
            val points = o.getJSONObject("points")
            WiezenGame(
                o.getJSONArray("names").let { n -> List(4) { n.getString(it) } },
                List(rounds.length()) { i ->
                    val r = rounds.getJSONObject(i)
                    WiezenRound(
                        Bid.valueOf(r.getString("bid")), r.getInt("level"), r.getJSONArray("players").ints(),
                        r.getInt("tricks"), r.getJSONArray("won").ints().toSet(), r.getBoolean("doubled"), r.kind(),
                    )
                },
                points.keys().asSequence().associateWith { points.getInt(it) },
                o.kind(),
            )
        }.getOrDefault(WiezenGame())
    }
}
