package be.industriaapp

import be.industriaapp.data.ChessEnd
import be.industriaapp.data.ChessGame
import be.industriaapp.data.ChessMove
import be.industriaapp.data.ChessPosition
import be.industriaapp.data.FourInARow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardGamesTest {
    /** Counts every way the next [depth] turns can go. The right numbers are known for these positions. */
    private fun count(position: ChessPosition, depth: Int): Int = if (depth == 0) 1 else position.moves.sumOf { count(position.play(it), depth - 1) }

    @Test fun `knows every chess move`() {
        assertEquals(8902, count(ChessGame().position, 3))
        // Castling, taking in passing, promotion and pinned pieces.
        assertEquals(97862, count(ChessPosition.read("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq -"), 3))
        assertEquals(43238, count(ChessPosition.read("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - -"), 4))
        assertEquals(9467, count(ChessPosition.read("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq -"), 3))
        assertEquals(62379, count(ChessPosition.read("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ -"), 3))
    }

    private fun play(vararg moves: String) = moves.fold(ChessGame()) { game, move ->
        game.play(game.position.moves.first { ChessPosition.name(it.from) + ChessPosition.name(it.to) == move })
    }

    @Test fun `sees how a chess game ends`() {
        val mate = play("f2f3", "e7e5", "g2g4", "d8h4")
        assertEquals(ChessEnd.MATE, mate.end)
        assertNull(mate.back(1).end)
        val around = arrayOf("g1f3", "g8f6", "f3g1", "f6g8")
        assertNull(play(*around).end)
        assertEquals(ChessEnd.REPETITION, play(*around, *around).end)
        assertEquals(ChessEnd.STALEMATE, ChessGame(listOf(ChessPosition.read("7k/5Q2/6K1/8/8/8/8/8 b - -"))).end)
        assertEquals(ChessEnd.TOO_FEW_PIECES, ChessGame(listOf(ChessPosition.read("7k/8/6K1/8/8/8/8/6N1 b - -"))).end)
    }

    @Test fun `plays chess`() {
        // Mate in one, and a queen that is free to take.
        assertEquals(ChessMove(56, 0), ChessPosition.read("6k1/5ppp/8/8/8/8/5PPP/R5K1 w - -").best(3))
        assertEquals(ChessMove(60, 28), ChessPosition.read("4k3/8/8/4q3/8/8/8/4R1K1 w - -").best(1))
        val start = System.nanoTime()
        val middle = ChessPosition.read("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq -")
        assertTrue(middle.best(3) in middle.moves)
        println("CHESS ${(System.nanoTime() - start) / 1_000_000} ms")
    }

    @Test fun `plays four in a row`() {
        val won = listOf(0, 1, 0, 1, 0, 1, 0).fold(FourInARow()) { game, column -> game.drop(column) }
        assertEquals(1, won.winner)
        assertEquals(setOf(14, 21, 28, 35), won.line.toSet())
        assertEquals(won, won.drop(3))
        assertEquals(2, listOf(6, 0, 1, 1, 2, 2, 3, 2, 3, 3, 5, 3).fold(FourInARow()) { game, column -> game.drop(column) }.winner)
        // Wins when it can, and otherwise stops the other.
        assertEquals(0, FourInARow(listOf(0, 1, 0, 1, 0, 1)).best(2))
        assertEquals(0, FourInARow(listOf(0, 1, 0, 1, 0)).best(2))
        val start = System.nanoTime()
        assertTrue(FourInARow(listOf(3)).best(7) in 0..6)
        println("FOUR ${(System.nanoTime() - start) / 1_000_000} ms")
    }
}
