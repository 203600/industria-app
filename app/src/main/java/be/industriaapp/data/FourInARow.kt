package be.industriaapp.data

/**
 * Four in a row on seven columns of six. [moves] are the chosen columns. The players are 1, who starts, and 2.
 * FourInARow.swift has the same rules and the same opponent.
 */
data class FourInARow(val moves: List<Int> = emptyList()) {
    /** 0 is an empty place. Counted from the top left, row by row. */
    val cells: List<Int> = IntArray(COLUMNS * ROWS).also { cells -> moves.forEachIndexed { turn, column -> cells[lowest(cells, column)] = turn % 2 + 1 } }.toList()
    val turn get() = moves.size % 2 + 1

    /** Where the last disc fell. */
    val last: Int? get() = moves.lastOrNull()?.let { column -> (0 until ROWS).map { it * COLUMNS + column }.first { cells[it] != 0 } }

    /** The four or more places in a row, or an empty list. */
    val line: List<Int> = lines.filter { line -> cells[line[0]] != 0 && line.all { cells[it] == cells[line[0]] } }.flatMap { it.toList() }.distinct()
    val winner: Int? get() = line.firstOrNull()?.let { cells[it] }
    val over get() = winner != null || moves.size == cells.size

    fun canDrop(column: Int) = !over && cells[column] == 0
    fun drop(column: Int) = if (canDrop(column)) copy(moves = moves + column) else this

    /** The column the phone plays, looking [depth] turns ahead. */
    fun best(depth: Int): Int {
        val board = cells.toIntArray()
        return order.filter { board[it] == 0 }.shuffled().sortedBy { kotlin.math.abs(it - 3) }.maxBy { column ->
            val place = lowest(board, column)
            board[place] = turn
            (-search(board, 3 - turn, depth - 1, -WIN * 2, WIN * 2, place)).also { board[place] = 0 }
        }
    }

    companion object {
        const val COLUMNS = 7
        const val ROWS = 6
        private const val WIN = 100_000

        /** The middle takes part in the most lines, so looking there first saves time. */
        private val order = listOf(3, 2, 4, 1, 5, 0, 6)

        private val lines: List<IntArray> = buildList {
            for (row in 0 until ROWS) for (column in 0 until COLUMNS) for ((down, right) in listOf(0 to 1, 1 to 0, 1 to 1, 1 to -1)) {
                if (row + 3 * down < ROWS && column + 3 * right in 0 until COLUMNS) add(IntArray(4) { (row + it * down) * COLUMNS + column + it * right })
            }
        }
        private val through = List(COLUMNS * ROWS) { place -> lines.filter { place in it } }

        private fun lowest(cells: IntArray, column: Int) = (ROWS - 1 downTo 0).first { cells[it * COLUMNS + column] == 0 } * COLUMNS + column

        /** How good the board is for [player], who is next, after a disc fell on [last]. */
        private fun search(cells: IntArray, player: Int, depth: Int, low: Int, high: Int, last: Int): Int {
            if (through[last].any { line -> line.all { cells[it] == cells[last] } }) return -WIN - depth
            if (cells.none { it == 0 }) return 0
            if (depth <= 0) return value(cells, player)
            var best = low
            for (column in order) {
                if (cells[column] != 0) continue
                val place = lowest(cells, column)
                cells[place] = player
                val score = -search(cells, 3 - player, depth - 1, -high, -best, place)
                cells[place] = 0
                if (score > best) best = score
                if (best >= high) break
            }
            return best
        }

        /** Lines that only one player still can fill count for that player. */
        private fun value(cells: IntArray, player: Int) = lines.sumOf { line ->
            val mine = line.count { cells[it] == player }
            val theirs = line.count { cells[it] == 3 - player }
            if (theirs == 0) mine * mine else if (mine == 0) -theirs * theirs else 0
        }
    }
}
