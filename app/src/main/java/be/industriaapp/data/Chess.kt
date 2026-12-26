package be.industriaapp.data

import kotlin.math.abs
import kotlin.math.sign

/** Squares count from 0 at a8, the top left, to 63 at h1. [promotion] is the piece a pawn becomes on the last row. */
data class ChessMove(val from: Int, val to: Int, val promotion: Int = 0)

/**
 * One position. White's pieces are positive and black's are negative. [castling] has a bit for each way that is still allowed,
 * and [passant] is the square a pawn just jumped over, or -1. Chess.swift has the same rules and the same opponent.
 */
class ChessPosition(private val cells: IntArray, val white: Boolean, private val castling: Int, private val passant: Int) {
    operator fun get(square: Int) = cells[square]

    /** Two positions are the same when the same moves are possible, which counts for a draw by repetition. */
    override fun equals(other: Any?) = other is ChessPosition && white == other.white && castling == other.castling &&
        passant == other.passant && cells.contentEquals(other.cells)
    override fun hashCode() = cells.contentHashCode()

    val check get() = attacked(cells.indexOf(if (white) KING else -KING), !white)

    /** The moves that don't leave the own king in check. */
    val moves: List<ChessMove> by lazy { reachable().filter { !play(it).run { attacked(cells.indexOf(if (white) -KING else KING), white) } } }

    fun play(move: ChessMove): ChessPosition {
        val next = cells.copyOf()
        val piece = next[move.from]
        next[move.from] = 0
        next[move.to] = if (move.promotion != 0) move.promotion * piece.sign else piece
        var jumped = -1
        if (abs(piece) == PAWN) {
            if (move.to == passant) next[move.to + if (white) 8 else -8] = 0
            if (abs(move.to - move.from) == 16) {
                // Only when a pawn stands ready to take it.
                val beside = listOf(-1, 1).filter { move.to % 8 + it in 0..7 }.map { move.to + it }
                if (beside.any { next[it] == -piece }) jumped = (move.from + move.to) / 2
            }
        }
        if (abs(piece) == KING && abs(move.to - move.from) == 2) {
            val short = move.to > move.from
            next[(move.from + move.to) / 2] = ROOK * piece.sign
            next[if (short) move.from + 3 else move.from - 4] = 0
        }
        var ways = castling
        for (square in intArrayOf(move.from, move.to)) ways = ways and when (square) {
            60 -> 12; 63 -> 14; 56 -> 13; 4 -> 3; 7 -> 11; 0 -> 7
            else -> 15
        }
        return ChessPosition(next, !white, ways, jumped)
    }

    /** Every move the pieces can make, also those that would leave the king in check. */
    private fun reachable(): List<ChessMove> = buildList {
        for (from in 0..63) {
            val piece = cells[from]
            if (piece == 0 || piece > 0 != white) continue
            val kind = abs(piece)
            if (kind == PAWN) {
                val ahead = if (white) -8 else 8
                if (cells[from + ahead] == 0) {
                    pawn(from, from + ahead)
                    if (from / 8 == (if (white) 6 else 1) && cells[from + 2 * ahead] == 0) add(ChessMove(from, from + 2 * ahead))
                }
                for (side in -1..1 step 2) {
                    if (from % 8 + side !in 0..7) continue
                    val to = from + ahead + side
                    if (cells[to].sign == -piece.sign || to == passant) pawn(from, to)
                }
            } else {
                walk(from, kind) { to -> if (cells[to].sign != piece.sign) add(ChessMove(from, to)) }
            }
            if (kind == KING && castling and (if (white) 3 else 12) != 0 && !attacked(from, !white)) {
                if (castling and (if (white) 1 else 4) != 0 && cells[from + 1] == 0 && cells[from + 2] == 0 && !attacked(from + 1, !white)) add(ChessMove(from, from + 2))
                if (castling and (if (white) 2 else 8) != 0 && (1..3).all { cells[from - it] == 0 } && !attacked(from - 1, !white)) add(ChessMove(from, from - 2))
            }
        }
    }

    private fun MutableList<ChessMove>.pawn(from: Int, to: Int) {
        if (to / 8 == 0 || to / 8 == 7) promotions.forEach { add(ChessMove(from, to, it)) } else add(ChessMove(from, to))
    }

    /** Visits every square that a piece of this [kind] reaches from [from], including the first piece in its way. */
    private inline fun walk(from: Int, kind: Int, visit: (Int) -> Unit) {
        for (step in steps[kind]) {
            var row = from / 8
            var column = from % 8
            do {
                row += step[0]
                column += step[1]
                if (row !in 0..7 || column !in 0..7) break
                visit(row * 8 + column)
            } while (kind in BISHOP..QUEEN && cells[row * 8 + column] == 0)
        }
    }

    private fun attacked(square: Int, byWhite: Boolean): Boolean {
        val side = if (byWhite) 1 else -1
        // A white pawn takes upwards, so it stands one row below.
        val row = square / 8 + side
        if (row in 0..7) for (beside in -1..1 step 2) if (square % 8 + beside in 0..7 && cells[row * 8 + square % 8 + beside] == PAWN * side) return true
        for (kind in KNIGHT..KING) walk(square, kind) { if (cells[it] == kind * side) return true }
        return false
    }

    /** Bare kings, or only one knight or bishop extra, can never end in mate. */
    val tooFewPieces: Boolean get() {
        val rest = cells.map(::abs).filter { it != 0 && it != KING }
        return rest.isEmpty() || rest.size == 1 && rest[0] in KNIGHT..BISHOP
    }

    /** The move the phone plays, looking [depth] turns ahead. */
    fun best(depth: Int): ChessMove {
        var top = -MATE * 2
        var best = moves.first()
        for (move in sorted(moves.shuffled())) {
            val score = -play(move).search(depth - 1, -MATE * 2, -top, if (depth > 1) 4 else 0)
            if (score > top) { top = score; best = move }
        }
        return best
    }

    /** How good this position is for the player who is next. Takes are followed a little further, up to [extra] turns. */
    private fun search(depth: Int, low: Int, high: Int, extra: Int): Int {
        if (moves.isEmpty()) return if (check) -MATE - depth else 0
        if (depth <= 0 && extra == 0) return value()
        var best = low
        if (depth <= 0) best = maxOf(best, value())
        if (best >= high) return best
        for (move in sorted(if (depth > 0) moves else moves.filter { cells[it.to] != 0 || it.promotion == QUEEN })) {
            val score = -play(move).search(depth - 1, -high, -best, if (depth > 0) extra else extra - 1)
            if (score > best) best = score
            if (best >= high) break
        }
        return best
    }

    /** Good takes first, because that saves the most time. */
    private fun sorted(moves: List<ChessMove>) = moves.sortedByDescending { move ->
        (if (cells[move.to] != 0) 10 * worth[abs(cells[move.to])] - worth[abs(cells[move.from])] else 0) + worth[move.promotion]
    }

    private fun value(): Int {
        var total = 0
        for (square in 0..63) {
            val piece = cells[square]
            if (piece == 0) continue
            val row = if (piece > 0) 7 - square / 8 else square / 8
            // 0 at the edge and 3 in the middle.
            val middle = minOf(square / 8, 7 - square / 8, square % 8, 7 - square % 8)
            val place = when (abs(piece)) {
                PAWN -> row * 6 + if (square % 8 in 3..4) row * 4 else 0
                KNIGHT, BISHOP -> middle * 10 + if (row > 0) 10 else 0
                KING -> if (row == 0 && square % 8 !in 3..5) 25 else 0
                else -> 0
            }
            total += piece.sign * (worth[abs(piece)] + place)
        }
        return if (white) total else -total
    }

    companion object {
        const val PAWN = 1
        const val KNIGHT = 2
        const val BISHOP = 3
        const val ROOK = 4
        const val QUEEN = 5
        const val KING = 6
        val promotions = listOf(QUEEN, ROOK, BISHOP, KNIGHT)
        private const val MATE = 100_000
        private val worth = intArrayOf(0, 100, 320, 330, 500, 900, 0)

        private val straight = listOf(intArrayOf(0, 1), intArrayOf(1, 0), intArrayOf(0, -1), intArrayOf(-1, 0))
        private val slanted = listOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))
        private val jumps = listOf(1, 2).flatMap { a -> listOf(-1, 1).flatMap { s -> listOf(-1, 1).map { z -> intArrayOf(a * s, (3 - a) * z) } } }
        private val steps = listOf(emptyList(), emptyList(), jumps, slanted, straight, straight + slanted, straight + slanted)

        /** Reads the first four parts of a position in FEN, the usual way to write one down. */
        fun read(fen: String): ChessPosition {
            val (board, turn, ways, jumped) = fen.split(' ')
            val cells = board.filter { it != '/' }.flatMap { sign ->
                if (sign.isDigit()) List(sign.digitToInt()) { 0 } else listOf(("pnbrqk".indexOf(sign.lowercaseChar()) + 1) * if (sign.isUpperCase()) 1 else -1)
            }
            val passant = if (jumped == "-") -1 else (8 - jumped[1].digitToInt()) * 8 + (jumped[0] - 'a')
            return ChessPosition(cells.toIntArray(), turn == "w", ways.sumOf { "KQkq".indexOf(it).let { bit -> if (bit < 0) 0 else 1 shl bit } }, passant)
        }

        fun name(square: Int) = "${'a' + square % 8}${8 - square / 8}"
    }
}

enum class ChessEnd { MATE, STALEMATE, TOO_FEW_PIECES, REPETITION, FIFTY_MOVES }

/** A game with every position so far, so that moves can be taken back. */
data class ChessGame(
    val positions: List<ChessPosition> = listOf(ChessPosition.read("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -")),
    val played: List<ChessMove> = emptyList(),
) {
    val position get() = positions.last()

    fun play(move: ChessMove) = ChessGame(positions + position.play(move), played + move)
    fun back(turns: Int) = ChessGame(positions.dropLast(turns), played.dropLast(turns))

    val end: ChessEnd? by lazy {
        when {
            position.moves.isEmpty() -> if (position.check) ChessEnd.MATE else ChessEnd.STALEMATE
            position.tooFewPieces -> ChessEnd.TOO_FEW_PIECES
            positions.count { it == position } >= 3 -> ChessEnd.REPETITION
            quiet() >= 100 -> ChessEnd.FIFTY_MOVES
            else -> null
        }
    }

    /** Turns since a pawn moved or a piece was taken. */
    private fun quiet() = played.indices.reversed().takeWhile { positions[it][played[it].to] == 0 && abs(positions[it][played[it].from]) != ChessPosition.PAWN }.size
}
