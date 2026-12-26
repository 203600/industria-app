import Foundation

/// Four in a row on seven columns of six. `moves` are the chosen columns. The players are 1, who starts, and 2.
/// FourInARow.kt has the same rules and the same opponent.
struct FourInARow: Equatable {
    static let columns = 7
    static let rows = 6

    private(set) var moves: [Int] = []
    /// 0 is an empty place. Counted from the top left, row by row.
    private(set) var cells = Array(repeating: 0, count: 42)
    /// The four or more places in a row, or an empty list.
    private(set) var line: [Int] = []

    var turn: Int { moves.count % 2 + 1 }
    var winner: Int? { line.first.map { cells[$0] } }
    var over: Bool { winner != nil || moves.count == cells.count }

    init(_ moves: [Int] = []) { moves.forEach { drop($0) } }

    func canDrop(_ column: Int) -> Bool { !over && cells[column] == 0 }

    mutating func drop(_ column: Int) {
        guard canDrop(column) else { return }
        cells[Self.lowest(cells, column)] = turn
        moves.append(column)
        line = Set(Self.lines.filter { line in cells[line[0]] != 0 && line.allSatisfy { cells[$0] == cells[line[0]] } }.joined()).sorted()
    }

    mutating func takeBack(_ turns: Int) { self = FourInARow(moves.dropLast(turns)) }

    /// The column the phone plays, looking `depth` turns ahead.
    func best(_ depth: Int) -> Int {
        var board = cells
        var top = -Self.win * 2, best = 0
        for column in Self.order.shuffled().sorted(by: { abs($0 - 3) < abs($1 - 3) }) where board[column] == 0 {
            let place = Self.lowest(board, column)
            board[place] = turn
            let score = -Self.search(&board, 3 - turn, depth - 1, -Self.win * 2, Self.win * 2, place)
            board[place] = 0
            if score > top { (top, best) = (score, column) }
        }
        return best
    }

    private static let win = 100_000
    /// The middle takes part in the most lines, so looking there first saves time.
    private static let order = [3, 2, 4, 1, 5, 0, 6]

    private static let lines: [[Int]] = {
        var lines: [[Int]] = []
        for row in 0..<rows {
            for column in 0..<columns {
                for (down, right) in [(0, 1), (1, 0), (1, 1), (1, -1)] where row + 3 * down < rows && (0..<columns).contains(column + 3 * right) {
                    lines.append((0..<4).map { (row + $0 * down) * columns + column + $0 * right })
                }
            }
        }
        return lines
    }()
    private static let through: [[[Int]]] = (0..<42).map { place in lines.filter { $0.contains(place) } }

    private static func lowest(_ cells: [Int], _ column: Int) -> Int {
        var place = (rows - 1) * columns + column
        while cells[place] != 0 { place -= columns }
        return place
    }

    /// How good the board is for `player`, who is next, after a disc fell on `last`.
    private static func search(_ cells: inout [Int], _ player: Int, _ depth: Int, _ low: Int, _ high: Int, _ last: Int) -> Int {
        for line in through[last] where cells[line[0]] == cells[last] && cells[line[1]] == cells[last] && cells[line[2]] == cells[last] && cells[line[3]] == cells[last] {
            return -win - depth
        }
        if !cells[0..<columns].contains(0) { return 0 }
        if depth <= 0 { return value(cells, player) }
        var best = low
        for column in order where cells[column] == 0 {
            let place = lowest(cells, column)
            cells[place] = player
            let score = -search(&cells, 3 - player, depth - 1, -high, -best, place)
            cells[place] = 0
            best = max(best, score)
            if best >= high { break }
        }
        return best
    }

    /// Lines that only one player still can fill count for that player.
    private static func value(_ cells: [Int], _ player: Int) -> Int {
        var total = 0
        for line in lines {
            var mine = 0, theirs = 0
            for place in line {
                if cells[place] == player { mine += 1 } else if cells[place] != 0 { theirs += 1 }
            }
            if theirs == 0 { total += mine * mine } else if mine == 0 { total -= theirs * theirs }
        }
        return total
    }
}
