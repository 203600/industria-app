package be.industriaapp

import be.industriaapp.data.Bomb
import be.industriaapp.data.Bid
import be.industriaapp.data.CircleGame
import be.industriaapp.data.CircleRule
import be.industriaapp.data.Mexico
import be.industriaapp.data.PickMode
import be.industriaapp.data.Pimpampet
import be.industriaapp.data.PoepenGame
import be.industriaapp.data.PoepenRound
import be.industriaapp.data.Role
import be.industriaapp.data.Undercover
import be.industriaapp.data.WiezenGame
import be.industriaapp.data.WiezenKind
import be.industriaapp.data.WiezenRound
import be.industriaapp.ui.ShakeDetector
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

    @Test fun poepenScoresAndRounds() {
        var game = PoepenGame(List(3) { "" }, most = 3)
        assertEquals(listOf(1, 2, 3, 2, 1), game.cards)
        assertEquals(listOf(3, 2, 1, 1, 2, 3), game.copy(down = true).cards)
        assertEquals(listOf(10, 14, -4, -8), game.score(PoepenRound(listOf(0, 2, 2, 0), listOf(0, 2, 4, 4))))
        assertEquals(listOf(1, 2, 0), game.order)
        assertEquals(false, game.allowed(listOf(0, 1, 0)))
        game = game.copy(started = true, bids = listOf(1, 1, 0)).finish(listOf(0, 1, 0))
        assertEquals(listOf(-2, 12, 10), game.totals)
        assertEquals(listOf(1, 2), listOf(game.dealer, game.hand))
        val playing = game.copy(bids = listOf(0, 0, 1))
        assertEquals(playing, PoepenGame.read(playing.write()))
        assertEquals(game, PoepenGame.read(game.write()))
        assertEquals(game, playing.undo())
        assertEquals(listOf(1, 1, 0), game.undo().bids)
        repeat(4) { game = game.copy(bids = listOf(0, 0, 0)).finish(listOf(game.hand, 0, 0)) }
        assertTrue(game.finished)
        assertEquals(6, PoepenGame(most = 12).resized(8).most)
        assertEquals(PoepenGame(), PoepenGame.read("broken"))
    }

    @Test fun mexicoScores() {
        val throws = listOf(31, 32, 41, 65, 11, 66, 21).map { listOf(it % 10, it / 10) }
        assertEquals(listOf(31, 32, 41, 65, 100, 600, Mexico.MEXICO), throws.map(Mexico::score))
    }

    @Test fun mexicoRound() {
        fun Mexico.throwing(a: Int, b: Int) = roll().copy(dice = listOf(a, b))
        var game = Mexico(List(3) { 0 })
        assertEquals(game, game.next())
        game = game.throwing(4, 2).keep(0)
        val again = game.roll()
        assertEquals(4, again.dice[0])
        assertEquals(null, again.keep(0).kept)
        game = again.copy(dice = listOf(4, 3)).next()
        // The first player threw twice, so nobody may throw a third time.
        assertEquals(listOf(1, 2, 0), listOf(game.turn, game.limit, game.throws))
        assertEquals(false, game.roll().roll().canThrow)
        game = game.throwing(1, 2).next()
        assertEquals(2, game.limit)
        game = game.throwing(1, 3).next()
        assertEquals(listOf(2), game.losers)
        assertEquals(listOf(0, 0, 2), game.lost)
        assertEquals(Mexico(listOf(0, 0, 2), 2), game.newRound())
        // After a Mexico by the first player, the next one sets the number of throws.
        val lead = Mexico(List(3) { 0 }).throwing(2, 1).next()
        assertEquals(3, lead.limit)
        assertEquals(1, lead.throwing(6, 5).next().limit)
    }

    @Test fun undercoverRolesAndEnd() {
        repeat(50) {
            val game = Undercover.start(List(7) { "P$it" }, 2, true)
            assertEquals(mapOf(Role.CIVILIAN to 4, Role.UNDERCOVER to 2, Role.MR_WHITE to 1), game.roles.groupingBy { it }.eachCount())
            assertTrue(game.word != game.undercoverWord)
        }
        val game = Undercover(List(4) { "P$it" }, listOf(Role.CIVILIAN, Role.UNDERCOVER, Role.CIVILIAN, Role.CIVILIAN), "a", "b")
        assertEquals(null, game.civiliansWon)
        assertEquals(true, game.voteOut(1).civiliansWon)
        assertEquals(null, game.voteOut(0).civiliansWon)
        assertEquals(false, game.voteOut(0).voteOut(2).civiliansWon)
        assertEquals(false, game.copy(whiteGuessed = true).civiliansWon)
        // The civilians are always the majority at the start.
        for (n in 3..12) for (white in listOf(false, true)) if (!white || n >= 5) {
            val others = Undercover.most(n, white) + if (white) 1 else 0
            assertTrue("$n $white", n - others > others)
        }
    }

    @Test fun everyWordPairDiffersInEachLanguage() {
        listOf("en", "nl", "fr").forEach { language ->
            Lang.use(language)
            assertTrue(Undercover.words.size >= 50)
            Undercover.words.forEach { (a, b) -> assertTrue("$a $b", a != b) }
        }
        Lang.use("en")
    }

    @Test fun bombGoesOffInTime() {
        repeat(200) { assertTrue(Bomb.fuse() in 15_000..50_000) }
        assertEquals(listOf(1000L, 500L, 280L), listOf(0L, 30_000L, 60_000L).map(Bomb::pause))
        val all = Bomb.categories
        assertEquals(all.size, all.toSet().size)
        assertEquals(all.last(), Bomb.category(all.dropLast(1).toSet()))
        assertTrue(Bomb.category(all.toSet()) in all)
    }

    @Test fun pimpampet() {
        listOf("en", "nl", "fr").forEach { language ->
            Lang.use(language)
            val all = Pimpampet.questions
            assertEquals(all.size, all.toSet().size)
            assertEquals(all.last(), Pimpampet.question(all.dropLast(1).toSet()))
            repeat(200) { assertTrue(Pimpampet.letter('B').let { it != 'B' && it in Pimpampet.letters }) }
        }
        Lang.use("en")
        val start = Pimpampet.start(listOf("A", "B")).copy(letter = 'K')
        var game = start.give(1)
        assertEquals(listOf(listOf(0, 1), null, 'K'), listOf(game.cards, game.letter, game.lastLetter))
        assertTrue(game.question != start.question)
        // A wrong tap gives the same question and letter back.
        assertEquals(start, game.before)
        assertEquals(listOf(0, 1), game.give(null).cards)
        repeat(8) { game = game.give(1) }
        assertEquals(null, game.winner)
        game = game.give(1)
        assertEquals(1, game.winner)
        assertEquals(listOf(listOf(0, 0), null, null), game.again().let { listOf(it.cards, it.winner, it.before) })
        // Every question comes once before one comes back.
        game = Pimpampet.start(listOf("A", "B"))
        val seen = List(Pimpampet.questions.size) { game.question.also { game = game.give(null) } }
        assertEquals(seen.size, seen.toSet().size)
        assertEquals(1, game.used.size)
    }

    @Test fun circleOfDeath() {
        listOf("en", "nl", "fr").forEach { language ->
            Lang.use(language)
            assertEquals(13, CircleGame.rules.map { it.title }.toSet().size)
        }
        Lang.use("en")
        var game = CircleGame.start(listOf("A", "B", "C"))
        assertEquals(52, game.circle.toSet().size)
        fun take(rank: Int) { game = game.take(game.circle.indexOfFirst { it?.rank == rank }) }
        take(5)
        take(8)
        game = game.note("with C")
        take(5)
        assertEquals(listOf(0, 2, 49), listOf(game.turn, game.drawer, game.circle.count { it != null }))
        assertEquals(mapOf(5 to 2), game.masters)
        assertEquals(listOf(1 to "with C"), game.notes.values.toList())
        // Nothing happens where a card is gone.
        assertEquals(game, game.take(game.circle.indexOf(null)))
        repeat(3) { take(13) }
        assertEquals(false, game.lastKing)
        take(13)
        assertTrue(game.lastKing)
        repeat(60) { game = game.takeAny() }
        assertTrue(game.circle.all { it == null })
        val rules = mapOf(6 to CircleRule("Example", "Do \"this\""))
        assertEquals(rules, CircleGame.read(CircleGame.write(rules)))
        assertEquals(emptyMap<Int, CircleRule>(), CircleGame.read(null))
    }

    @Test fun shakingNeedsTwoHardMoves() {
        val shake = ShakeDetector()
        assertEquals(listOf(false, false, false, true, false, false), listOf(9.8f to 0L, 25f to 100L, 25f to 120L, 25f to 300L, 25f to 500L, 25f to 2000L).map { (force, time) -> shake.moved(force, time) })
    }

    @Test fun picksFingers() {
        val five = (1..5).toList()
        assertEquals(1, PickMode.ONE.pick(five).size)
        assertEquals(listOf(2, 3), PickMode.TEAMS_2.pick(five).values.groupingBy { it }.eachCount().values.sorted())
        assertEquals(five, PickMode.ORDER.pick(five).values.sorted())
        assertEquals(five.toSet(), List(300) { PickMode.ONE.pick(five).keys.single() }.toSet())
        // Everyone has the same chance, also whoever came first or last.
        val wins = List(50_000) { PickMode.ONE.pick(five).keys.single() }.groupingBy { it }.eachCount()
        assertTrue("$wins", wins.values.all { it in 9_300..10_700 })
    }
}
