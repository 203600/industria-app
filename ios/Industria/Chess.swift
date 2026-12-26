import Foundation

enum ChessPiece {
    static let pawn = 1, knight = 2, bishop = 3, rook = 4, queen = 5, king = 6
    static let promotions = [queen, rook, bishop, knight]
}

/// Squares count from 0 at a8, the top left, to 63 at h1. `promotion` is the piece a pawn becomes on the last row.
struct ChessMove: Equatable {
    let from: Int
    let to: Int
    var promotion = 0
}

/// One position. White's pieces are positive and black's are negative. `castling` has a bit for each way that is still allowed,
/// and `passant` is the square a pawn just jumped over, or -1. Chess.kt has the same rules and the same opponent.
/// Two positions are equal when the same moves are possible, which counts for a draw by repetition.
struct ChessPosition: Equatable {
    private(set) var cells: [Int]
    private(set) var white: Bool
    private var castling: Int
    private var passant: Int

    /// Reads the first four parts of a position in FEN, the usual way to write one down.
    init(_ fen: String) {
        let parts = fen.split(separator: " ").map(String.init)
        let signs = Array("pnbrqk")
        cells = parts[0].filter { $0 != "/" }.flatMap { sign -> [Int] in
            if let empty = sign.wholeNumberValue { return Array(repeating: 0, count: empty) }
            let kind = signs.firstIndex(of: Character(sign.lowercased()))! + 1
            return [sign.isUppercase ? kind : -kind]
        }
        white = parts[1] == "w"
        castling = 0
        for (bit, way) in "KQkq".enumerated() where parts[2].contains(way) { castling |= 1 << bit }
        passant = -1
        if parts[3] != "-" {
            let square = Array(parts[3].utf8)
            passant = (8 - Int(square[1] - 48)) * 8 + Int(square[0] - 97)
        }
    }

    static func name(_ square: Int) -> String { "\(Array("abcdefgh")[square % 8])\(8 - square / 8)" }

    var check: Bool { attacked(cells.firstIndex(of: white ? ChessPiece.king : -ChessPiece.king)!, byWhite: !white) }

    /// The moves that don't leave the own king in check.
    func moves() -> [ChessMove] {
        reachable().filter { move in
            let next = play(move)
            return !next.attacked(next.cells.firstIndex(of: white ? ChessPiece.king : -ChessPiece.king)!, byWhite: !white)
        }
    }

    func play(_ move: ChessMove) -> ChessPosition {
        var next = self
        let piece = cells[move.from], side = piece.signum(), kind = abs(piece)
        next.cells[move.from] = 0
        next.cells[move.to] = move.promotion != 0 ? move.promotion * side : piece
        next.passant = -1
        if kind == ChessPiece.pawn {
            if move.to == passant { next.cells[move.to + (white ? 8 : -8)] = 0 }
            if abs(move.to - move.from) == 16 {
                // Only when a pawn stands ready to take it.
                for beside in [-1, 1] where (0..<8).contains(move.to % 8 + beside) && cells[move.to + beside] == -piece {
                    next.passant = (move.from + move.to) / 2
                }
            }
        }
        if kind == ChessPiece.king, abs(move.to - move.from) == 2 {
            next.cells[(move.from + move.to) / 2] = ChessPiece.rook * side
            next.cells[move.to > move.from ? move.from + 3 : move.from - 4] = 0
        }
        for square in [move.from, move.to] {
            switch square {
            case 60: next.castling &= 12
            case 63: next.castling &= 14
            case 56: next.castling &= 13
            case 4: next.castling &= 3
            case 7: next.castling &= 11
            case 0: next.castling &= 7
            default: break
            }
        }
        next.white.toggle()
        return next
    }

    /// Every move the pieces can make, also those that would leave the king in check.
    private func reachable() -> [ChessMove] {
        var found: [ChessMove] = []
        func pawn(_ from: Int, _ to: Int) {
            if to / 8 == 0 || to / 8 == 7 {
                for piece in ChessPiece.promotions { found.append(ChessMove(from: from, to: to, promotion: piece)) }
            } else {
                found.append(ChessMove(from: from, to: to))
            }
        }
        for from in 0..<64 {
            let piece = cells[from], kind = abs(piece), side = piece.signum()
            if piece == 0 || (piece > 0) != white { continue }
            if kind == ChessPiece.pawn {
                let ahead = white ? -8 : 8
                if cells[from + ahead] == 0 {
                    pawn(from, from + ahead)
                    if from / 8 == (white ? 6 : 1), cells[from + 2 * ahead] == 0 { found.append(ChessMove(from: from, to: from + 2 * ahead)) }
                }
                for beside in [-1, 1] where (0..<8).contains(from % 8 + beside) {
                    let to = from + ahead + beside
                    if cells[to].signum() == -side || to == passant { pawn(from, to) }
                }
            } else {
                walk(from, kind) { to in
                    if cells[to].signum() != side { found.append(ChessMove(from: from, to: to)) }
                    return true
                }
            }
            if kind == ChessPiece.king, castling & (white ? 3 : 12) != 0, !attacked(from, byWhite: !white) {
                if castling & (white ? 1 : 4) != 0, cells[from + 1] == 0, cells[from + 2] == 0, !attacked(from + 1, byWhite: !white) {
                    found.append(ChessMove(from: from, to: from + 2))
                }
                if castling & (white ? 2 : 8) != 0, cells[from - 1] == 0, cells[from - 2] == 0, cells[from - 3] == 0, !attacked(from - 1, byWhite: !white) {
                    found.append(ChessMove(from: from, to: from - 2))
                }
            }
        }
        return found
    }

    /// Visits every square that a piece of this kind reaches, including the first piece in its way, until `visit` answers false.
    private func walk(_ from: Int, _ kind: Int, _ visit: (Int) -> Bool) {
        for (down, right) in Self.steps[kind] {
            var row = from / 8 + down, column = from % 8 + right
            while row >= 0, row < 8, column >= 0, column < 8 {
                if !visit(row * 8 + column) { return }
                if kind == ChessPiece.knight || kind == ChessPiece.king || cells[row * 8 + column] != 0 { break }
                row += down
                column += right
            }
        }
    }

    private func attacked(_ square: Int, byWhite: Bool) -> Bool {
        let side = byWhite ? 1 : -1
        // A white pawn takes upwards, so it stands one row below.
        let row = square / 8 + side
        if row >= 0, row < 8 {
            for column in [square % 8 - 1, square % 8 + 1] where column >= 0 && column < 8 && cells[row * 8 + column] == ChessPiece.pawn * side { return true }
        }
        var found = false
        for kind in ChessPiece.knight...ChessPiece.king {
            walk(square, kind) { place in
                if cells[place] == kind * side { found = true }
                return !found
            }
            if found { return true }
        }
        return false
    }

    /// Bare kings, or only one knight or bishop extra, can never end in mate.
    var tooFewPieces: Bool {
        let rest = cells.map(abs).filter { $0 != 0 && $0 != ChessPiece.king }
        return rest.isEmpty || rest == [ChessPiece.knight] || rest == [ChessPiece.bishop]
    }

    /// The move the phone plays, looking `depth` turns ahead.
    func best(_ depth: Int) -> ChessMove? {
        var top = -Self.mate * 2
        var best: ChessMove?
        for move in sorted(moves().shuffled()) {
            let score = -play(move).search(depth - 1, -Self.mate * 2, -top, depth > 1 ? 4 : 0)
            if score > top { (top, best) = (score, move) }
        }
        return best
    }

    /// How good this position is for the player who is next. Takes are followed a little further, up to `extra` turns.
    private func search(_ depth: Int, _ low: Int, _ high: Int, _ extra: Int) -> Int {
        let moves = self.moves()
        if moves.isEmpty { return check ? -Self.mate - depth : 0 }
        if depth <= 0, extra == 0 { return value }
        var best = depth <= 0 ? max(low, value) : low
        if best >= high { return best }
        for move in sorted(depth > 0 ? moves : moves.filter { cells[$0.to] != 0 || $0.promotion == ChessPiece.queen }) {
            best = max(best, -play(move).search(depth - 1, -high, -best, depth > 0 ? extra : extra - 1))
            if best >= high { break }
        }
        return best
    }

    /// Good takes first, because that saves the most time.
    private func sorted(_ moves: [ChessMove]) -> [ChessMove] {
        let rated = moves.map { move -> (move: ChessMove, rate: Int) in
            let taken = cells[move.to] == 0 ? 0 : 10 * Self.worth[abs(cells[move.to])] - Self.worth[abs(cells[move.from])]
            return (move, taken + Self.worth[move.promotion])
        }
        return rated.sorted { $0.rate > $1.rate }.map(\.move)
    }

    private var value: Int {
        var total = 0
        for square in 0..<64 where cells[square] != 0 {
            let piece = cells[square], kind = abs(piece), column = square % 8
            let row = piece > 0 ? 7 - square / 8 : square / 8
            // 0 at the edge and 3 in the middle.
            let middle = min(row, 7 - row, column, 7 - column)
            var place = 0
            if kind == ChessPiece.pawn {
                place = row * 6 + (column == 3 || column == 4 ? row * 4 : 0)
            } else if kind == ChessPiece.knight || kind == ChessPiece.bishop {
                place = middle * 10 + (row > 0 ? 10 : 0)
            } else if kind == ChessPiece.king, row == 0, column < 3 || column > 5 {
                place = 25
            }
            total += piece.signum() * (Self.worth[kind] + place)
        }
        return white ? total : -total
    }

    private static let mate = 100_000
    private static let worth = [0, 100, 320, 330, 500, 900, 0]
    private static let straight = [(0, 1), (1, 0), (0, -1), (-1, 0)]
    private static let slanted = [(1, 1), (1, -1), (-1, 1), (-1, -1)]
    private static let jumps = [(1, 2), (1, -2), (-1, 2), (-1, -2), (2, 1), (2, -1), (-2, 1), (-2, -1)]
    /// By kind of piece. A pawn moves in its own way.
    private static let steps: [[(Int, Int)]] = [[], [], jumps, slanted, straight, straight + slanted, straight + slanted]
}

enum ChessEnd { case mate, stalemate, tooFewPieces, repetition, fiftyMoves }

/// A game with every position so far, so that moves can be taken back.
struct ChessGame: Equatable {
    private(set) var positions: [ChessPosition]
    private(set) var played: [ChessMove] = []
    /// The possible moves now.
    private(set) var moves: [ChessMove]
    private(set) var end: ChessEnd?

    init(_ start: ChessPosition = ChessPosition("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -")) {
        positions = [start]
        moves = []
        update()
    }

    var position: ChessPosition { positions[positions.count - 1] }

    mutating func play(_ move: ChessMove) {
        positions.append(position.play(move))
        played.append(move)
        update()
    }

    mutating func takeBack(_ turns: Int) {
        positions.removeLast(turns)
        played.removeLast(turns)
        update()
    }

    private mutating func update() {
        moves = position.moves()
        let now = position
        if moves.isEmpty {
            end = now.check ? .mate : .stalemate
        } else if now.tooFewPieces {
            end = .tooFewPieces
        } else if positions.filter({ $0 == now }).count >= 3 {
            end = .repetition
        } else {
            end = quiet >= 100 ? .fiftyMoves : nil
        }
    }

    /// Turns since a pawn moved or a piece was taken.
    private var quiet: Int {
        var turns = 0
        for index in played.indices.reversed() {
            let before = positions[index].cells, move = played[index]
            if before[move.to] != 0 || abs(before[move.from]) == ChessPiece.pawn { break }
            turns += 1
        }
        return turns
    }
}
