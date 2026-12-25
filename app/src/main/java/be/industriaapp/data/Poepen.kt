package be.industriaapp.data

import be.industriaapp.t
import org.json.JSONArray
import org.json.JSONObject

/** What each player bid and won in one round. */
data class PoepenRound(val bids: List<Int>, val won: List<Int>)

/**
 * The score sheet of Chinees poepen, also called boerenbridge or Oh Hell: everyone bids how many tricks
 * they will win, and only an exact bid pays. The usual points come from Stay & Play's rules.
 * Poepen.swift has the same rules.
 */
data class PoepenGame(
    val names: List<String> = List(4) { "" },
    /** The most cards that anyone gets in a round. */
    val most: Int = 8,
    /** Starts with the most cards and goes down first, instead of up. */
    val down: Boolean = false,
    val exact: Int = 10,
    val perTrick: Int = 2,
    val perMiss: Int = 2,
    val started: Boolean = false,
    val rounds: List<PoepenRound> = emptyList(),
    /** The bids of the round that is being played, or null while the players still bid. */
    val bids: List<Int>? = null,
) {
    val players get() = names.size

    /** The number of cards in every round. */
    val cards: List<Int> get() = if (down) (most downTo 1) + (1..most) else (1..most) + (most - 1 downTo 1)
    val finished get() = rounds.size >= cards.size
    val hand get() = cards[rounds.size]

    /** The dealer moves one place every round. */
    val dealer get() = rounds.size % players

    /** The players in the order in which they bid. The dealer is last. */
    val order get() = List(players) { (dealer + 1 + it) % players }

    fun name(player: Int) = names[player].ifBlank { t("Player ${player + 1}", "Speler ${player + 1}", "Joueur ${player + 1}") }

    /** The bids may not add up to the number of tricks, so that someone always fails. */
    fun allowed(bids: List<Int>) = bids.sum() != hand

    fun score(round: PoepenRound) = round.bids.zip(round.won) { bid, won -> if (bid == won) exact + won * perTrick else -kotlin.math.abs(bid - won) * perMiss }

    val totals get() = rounds.map(::score).fold(List(players) { 0 }) { sum, score -> sum.zip(score, Int::plus) }

    fun finish(won: List<Int>) = copy(rounds = rounds + PoepenRound(bids!!, won), bids = null)

    /** Goes back one step: to the bids of this round, or to the tricks of the last one. */
    fun undo() = when {
        bids != null -> copy(bids = null)
        rounds.isNotEmpty() -> copy(rounds = rounds.dropLast(1), bids = rounds.last().bids)
        else -> copy(started = false)
    }

    fun resized(players: Int) = copy(names = List(players) { names.getOrElse(it) { "" } }, most = most.coerceAtMost(mostFor(players)))

    fun write(): String = JSONObject()
        .put("names", JSONArray(names)).put("most", most).put("down", down).put("started", started)
        .put("exact", exact).put("perTrick", perTrick).put("perMiss", perMiss)
        .put("rounds", JSONArray(rounds.map { JSONObject().put("bids", JSONArray(it.bids)).put("won", JSONArray(it.won)) }))
        .putOpt("bids", bids?.let { JSONArray(it) })
        .toString()

    companion object {
        /** One card is left over to turn up for trumps. */
        fun mostFor(players: Int) = 51 / players

        fun read(text: String?): PoepenGame = runCatching {
            val o = JSONObject(text!!)
            fun JSONArray.ints() = List(length()) { getInt(it) }
            val rounds = o.getJSONArray("rounds")
            PoepenGame(
                o.getJSONArray("names").let { n -> List(n.length()) { n.getString(it) } },
                o.getInt("most"), o.getBoolean("down"), o.getInt("exact"), o.getInt("perTrick"), o.getInt("perMiss"), o.getBoolean("started"),
                List(rounds.length()) { i -> rounds.getJSONObject(i).let { PoepenRound(it.getJSONArray("bids").ints(), it.getJSONArray("won").ints()) } },
                o.optJSONArray("bids")?.ints(),
            )
        }.getOrDefault(PoepenGame())
    }
}
