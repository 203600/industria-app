package be.industriaapp.data

import kotlin.random.Random

/**
 * The dice game Mexico. The first player of a round throws up to three times, and nobody after that may
 * throw more often. Only the last throw counts, and the lowest one loses. Mexico.swift has the same rules.
 */
data class Mexico(
    /** Points lost by each player. */
    val lost: List<Int> = List(4) { 0 },
    val turn: Int = 0,
    val dice: List<Int> = listOf(2, 1),
    /** The die that stays on the table, 0 or 1. */
    val kept: Int? = null,
    val throws: Int = 0,
    val limit: Int = 3,
    /** The throws of this round, by player. */
    val scores: Map<Int, Int> = emptyMap(),
    /** Who lost the round, once everyone has played. */
    val losers: List<Int> = emptyList(),
) {
    val players get() = lost.size
    val finished get() = losers.isNotEmpty()
    val canThrow get() = !finished && throws < limit
    val canKeep get() = canThrow && throws > 0

    fun roll(random: Random = Random.Default) =
        if (canThrow) copy(dice = dice.mapIndexed { i, die -> if (i == kept) die else random.nextInt(1, 7) }, throws = throws + 1) else this

    fun keep(die: Int) = if (canKeep) copy(kept = die.takeIf { it != kept }) else this

    /** Ends the turn. */
    fun next(): Mexico {
        if (finished || throws == 0) return this
        val score = score(dice)
        // Whoever starts sets how often the others may throw. After a Mexico the next player does that.
        val leads = scores.values.all { it == MEXICO }
        val all = scores + (turn to score)
        val turnOver = copy(scores = all, limit = if (leads) (if (score == MEXICO) 3 else throws) else limit, kept = null, throws = 0)
        if (all.size < players) return turnOver.copy(turn = (turn + 1) % players)
        val lowest = all.values.min()
        val losers = all.filterValues { it == lowest }.keys.sorted()
        val stake = if (MEXICO in all.values) 2 else 1
        return turnOver.copy(losers = losers, lost = lost.mapIndexed { i, n -> if (i in losers) n + stake else n })
    }

    /** The loser starts the next round. */
    fun newRound() = Mexico(lost, losers.firstOrNull() ?: turn)

    companion object {
        const val MEXICO = 1000

        /** The highest die counts for ten, doubles beat everything else, and 21 beats all. */
        fun score(dice: List<Int>): Int {
            val (low, high) = dice.sorted()
            return if (high == 2 && low == 1) MEXICO else if (high == low) high * 100 else high * 10 + low
        }

        fun label(score: Int) = if (score == MEXICO) "Mexico" else "$score"
    }
}
