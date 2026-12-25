package be.industriaapp

import be.industriaapp.data.Bid
import be.industriaapp.data.PickMode
import be.industriaapp.data.WiezenGame
import be.industriaapp.data.WiezenKind
import be.industriaapp.data.WiezenRound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GamesTest {
    private fun score(round: WiezenRound) = round.score(emptyMap())

    @Test fun pairs() {
        assertEquals(listOf(8, 8, -8, -8), score(WiezenRound(Bid.ASK, 8, listOf(0, 1), 8)))
        assertEquals(listOf(14, -14, 14, -14), score(WiezenRound(Bid.ASK, 9, listOf(0, 2), 10)))
        assertEquals(listOf(30, 30, -30, -30), score(WiezenRound(Bid.ASK, 8, listOf(0, 1), 13)))
        assertEquals(listOf(-14, -14, 14, 14), score(WiezenRound(Bid.ASK, 8, listOf(0, 1), 6)))
        assertEquals(listOf(-16, -16, 16, 16), score(WiezenRound(Bid.TROEL, 0, listOf(0, 1), 0)))
        assertEquals(listOf(30, 30, -30, -30), score(WiezenRound(Bid.TROEL, 0, listOf(0, 1), 13)))
    }

    @Test fun alone() {
        assertEquals(listOf(15, -5, -5, -5), score(WiezenRound(Bid.SOLO, 6, listOf(0), 7)))
        assertEquals(listOf(21, -7, -7, -7), score(WiezenRound(Bid.SOLO, 5, listOf(0), 11)))
        assertEquals(listOf(5, -15, 5, 5), score(WiezenRound(Bid.SOLO, 6, listOf(1), 5)))
        assertEquals(listOf(60, -20, -20, -20), score(WiezenRound(Bid.ABONDANCE, 9, listOf(0), won = setOf(0), doubled = true)))
        assertEquals(listOf(-180, 60, 60, 60), score(WiezenRound(Bid.SLIM, 0, listOf(0))))
    }

    @Test fun misereForEachPlayer() {
        assertEquals(listOf(12, 12, -12, -12), score(WiezenRound(Bid.SMALL_MISERE, 0, listOf(0, 1), won = setOf(0, 1))))
        assertEquals(listOf(24, -24, 0, 0), score(WiezenRound(Bid.SMALL_MISERE, 0, listOf(0, 1), won = setOf(0))))
    }

    private fun plain(bid: Bid, player: Int, tricks: Int) =
        score(WiezenRound(bid, 0, if (bid.side == be.industriaapp.data.Side.PAIR) listOf(player, player + 1) else listOf(player), tricks, kind = WiezenKind.PLAIN)).first()

    /** The examples from Stay & Play's rules. */
    @Test fun plainWiezen() {
        assertEquals(listOf(2, 4, 14, -6, -8), listOf(8, 10, 13, 7, 6).map { plain(Bid.ASK, 0, it) })
        assertEquals(listOf(6, 12, -12, -18), listOf(5, 7, 4, 3).map { plain(Bid.SOLO, 0, it) })
        assertEquals(28, plain(Bid.TROEL, 0, 13))
        assertEquals(listOf(15, -5, -5, -5), score(WiezenRound(Bid.ABONDANCE, 9, listOf(0), won = setOf(0), kind = WiezenKind.PLAIN)))
        assertEquals(listOf(-21, 7, 7, 7), score(WiezenRound(Bid.MISERE, 0, listOf(0), kind = WiezenKind.PLAIN)))
        assertEquals(listOf(90, -30, -30, -30), score(WiezenRound(Bid.SLIM, 0, listOf(0), won = setOf(0), kind = WiezenKind.PLAIN)))
    }

    @Test fun keepsBothKindsApart() {
        val game = WiezenGame(rounds = listOf(WiezenRound(Bid.ASK, 8, listOf(0, 1), 8), WiezenRound(Bid.ASK, 0, listOf(0, 1), 8, kind = WiezenKind.PLAIN)))
        assertEquals(listOf(8, 8, -8, -8), game.totals)
        assertEquals(listOf(2, 2, -2, -2), game.copy(kind = WiezenKind.PLAIN).totals)
        // What version 0.18.0 kept.
        val old = game.write().replace(Regex(""","kind":"(COLOUR|PLAIN)"|"kind":"(COLOUR|PLAIN)",?"""), "")
        assertEquals(2, WiezenGame.read(old).shown.size)
    }

    @Test fun everyRoundAddsUpToZeroAndHasALabel() {
        for (kind in WiezenKind.entries) Bid.of(kind).forEach { bid ->
            (bid.levels(kind).ifEmpty { listOf(0) }).forEach { level ->
                for (tricks in 0..13) assertEquals(0, score(WiezenRound(bid, level, if (bid.side == be.industriaapp.data.Side.PAIR) listOf(1, 3) else listOf(2), tricks, kind = kind)).sum())
            }
        }
        assertTrue(WiezenKind.entries.all { kind -> WiezenRound.keys(kind).map(WiezenRound::label).let { it.size == it.toSet().size } })
    }

    @Test fun keepsTheGame() {
        val game = WiezenGame(listOf("An", "", "Cas", "D"), listOf(WiezenRound(Bid.PICCOLO, 0, listOf(0, 3), 8, setOf(3), true)), mapOf("PICCOLO" to 5))
        assertEquals(game, WiezenGame.read(game.write()))
        assertEquals(WiezenGame(), WiezenGame.read("broken"))
        assertEquals(WiezenGame(), WiezenGame.read(null))
    }

    @Test fun picksFingers() {
        val five = (1..5).toList()
        assertEquals(1, PickMode.ONE.pick(five).size)
        assertEquals(listOf(2, 3), PickMode.TEAMS_2.pick(five).values.groupingBy { it }.eachCount().values.sorted())
        assertEquals(five, PickMode.ORDER.pick(five).values.sorted())
        assertEquals(five.toSet(), List(300) { PickMode.ONE.pick(five).keys.single() }.toSet())
    }
}
