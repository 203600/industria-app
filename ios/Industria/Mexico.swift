import Foundation

/// The dice game Mexico. The first player of a round throws up to three times, and nobody after that may
/// throw more often. Only the last throw counts, and the lowest one loses. Mexico.kt has the same rules.
struct Mexico: Equatable {
    /// Points lost by each player.
    var lost = Array(repeating: 0, count: 4)
    var turn = 0
    var dice = [2, 1]
    /// The die that stays on the table, 0 or 1.
    var kept: Int?
    var throwsDone = 0
    var limit = 3
    /// The throws of this round, by player.
    var scores: [Int: Int] = [:]
    /// Who lost the round, once everyone has played.
    var losers: [Int] = []

    static let mexico = 1000

    var players: Int { lost.count }
    var finished: Bool { !losers.isEmpty }
    var canThrow: Bool { !finished && throwsDone < limit }
    var canKeep: Bool { canThrow && throwsDone > 0 }

    mutating func roll() {
        guard canThrow else { return }
        for die in 0..<2 where die != kept { dice[die] = .random(in: 1...6) }
        throwsDone += 1
    }

    mutating func keep(_ die: Int) { if canKeep { kept = kept == die ? nil : die } }

    /// Ends the turn.
    mutating func next() {
        guard !finished, throwsDone > 0 else { return }
        let score = Self.score(dice)
        // Whoever starts sets how often the others may throw. After a Mexico the next player does that.
        if scores.values.allSatisfy({ $0 == Self.mexico }) { limit = score == Self.mexico ? 3 : throwsDone }
        scores[turn] = score
        kept = nil
        throwsDone = 0
        if scores.count < players {
            turn = (turn + 1) % players
            return
        }
        let lowest = scores.values.min()
        losers = scores.filter { $0.value == lowest }.keys.sorted()
        let stake = scores.values.contains(Self.mexico) ? 2 : 1
        for loser in losers { lost[loser] += stake }
    }

    /// The loser starts the next round.
    mutating func newRound() { self = Mexico(lost: lost, turn: losers.first ?? turn) }

    /// The highest die counts for ten, doubles beat everything else, and 21 beats all.
    static func score(_ dice: [Int]) -> Int {
        let low = dice.min()!, high = dice.max()!
        return high == 2 && low == 1 ? mexico : high == low ? high * 100 : high * 10 + low
    }

    static func label(_ score: Int) -> String { score == mexico ? "Mexico" : "\(score)" }
}
