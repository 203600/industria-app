import Foundation

/// How many play a bid: one or two against the others, or everyone who bid it for themselves.
enum Side { case alone, pair, each }

/// The bids of kleurenwiezen. Wiezen.kt has the same rules.
enum Bid: String, Codable, CaseIterable {
    case ask, solo, abondance, smallMisere, piccolo, misere, openMisere, troel, slim

    var side: Side {
        switch self {
        case .ask, .troel: return .pair
        case .solo, .abondance, .slim: return .alone
        default: return .each
        }
    }

    /// The tricks that can be bid, when there is a choice.
    var levels: [Int] {
        switch self {
        case .ask: return Array(8...13)
        case .solo: return Array(5...8)
        case .abondance: return Array(9...12)
        default: return []
        }
    }

    /// The points depend on how many tricks were won.
    var countsTricks: Bool { self == .ask || self == .solo }

    var label: String {
        switch self {
        case .ask: return t("Ask and join", "Vraag en mee", "Demande et suit")
        case .solo: return t("Alone", "Alleen", "Seul")
        case .abondance: return "Abondance"
        case .smallMisere: return t("Small misère", "Kleine miserie", "Petite misère")
        case .piccolo: return "Piccolo"
        case .misere: return t("Misère", "Miserie", "Misère")
        case .openMisere: return t("Open misère", "Open miserie", "Misère étalée")
        case .troel: return "Troel"
        case .slim: return t("Solo slim", "Solo slim", "Solo chelem")
        }
    }

    func key(_ level: Int) -> String { levels.isEmpty ? rawValue : "\(rawValue)\(level)" }
}

/// One deal. `tricks` counts for asking, playing alone and troel. `won` holds the players who made any other bid.
struct WiezenRound: Codable, Equatable {
    var bid = Bid.ask
    var level = 8
    var players: [Int] = []
    var tricks = 8
    var won: Set<Int> = []
    var doubled = false

    static let troelAll = "troelAll"

    /// A common list of points. Every group has its own, so the student can change them.
    static let defaults: [(key: String, value: Int)] = [
        ("ask8", 8), ("ask9", 11), ("ask10", 14), ("ask11", 17), ("ask12", 20), ("ask13", 30), ("askShort", 3),
        ("solo5", 3), ("solo6", 4), ("solo7", 5), ("solo8", 7), ("soloShort", 1),
        ("abondance9", 10), ("abondance10", 15), ("abondance11", 20), ("abondance12", 30),
        ("smallMisere", 6), ("piccolo", 8), ("misere", 12), ("openMisere", 24),
        ("troel", 16), (troelAll, 30), ("slim", 60),
    ]

    static func standard(_ key: String) -> Int { defaults.first { $0.key == key }!.value }

    /// What each player gets. Together that is always zero.
    func score(_ points: [String: Int]) -> [Int] {
        func value(_ key: String) -> Int { points[key] ?? Self.standard(key) }
        var total = [0, 0, 0, 0]
        // `amount` is what every opponent pays, or gets when it is negative.
        func pay(_ side: [Int], _ amount: Int) {
            let others = (0..<4).filter { !side.contains($0) }
            for player in others { total[player] -= amount }
            for player in side { total[player] += amount * others.count / side.count }
        }
        if bid.countsTricks {
            pay(players, tricks >= level ? value(bid.key(min(tricks, bid.levels.last!)))
                : -(value(bid.key(level)) + (level - tricks) * value("\(bid.rawValue)Short")))
        } else if bid == .troel {
            pay(players, tricks == 13 ? value(Self.troelAll) : tricks >= 8 ? value(bid.rawValue) : -value(bid.rawValue))
        } else {
            for player in players { pay([player], value(bid.key(level)) * (won.contains(player) ? 1 : -1)) }
        }
        return total.map { doubled ? $0 * 2 : $0 }
    }

    static func label(_ key: String) -> String {
        if key == troelAll { return t("Troel, all 13 tricks", "Troel, alle 13 slagen", "Troel, les 13 plis") }
        for bid in Bid.allCases {
            if key == bid.rawValue { return bid.label }
            if key == "\(bid.rawValue)Short" { return t("\(bid.label), per trick short", "\(bid.label), per slag te kort", "\(bid.label), par pli manquant") }
            if let level = bid.levels.first(where: { bid.key($0) == key }) { return "\(bid.label) \(level)" }
        }
        return key
    }
}

/// A score sheet, kept on the phone.
struct WiezenGame: Codable, Equatable {
    /// Can hold empty names, which show as "Player 1".
    var names = ["", "", "", ""]
    var rounds: [WiezenRound] = []
    /// Only the points that the student changed.
    var points: [String: Int] = [:]

    func name(_ player: Int) -> String {
        let name = names[player].trimmingCharacters(in: .whitespaces)
        return name.isEmpty ? t("Player \(player + 1)", "Speler \(player + 1)", "Joueur \(player + 1)") : name
    }

    var totals: [Int] {
        rounds.map { $0.score(points) }.reduce([0, 0, 0, 0]) { sum, score in zip(sum, score).map(+) }
    }

    static func read(_ data: Data?) -> WiezenGame {
        data.flatMap { try? JSONDecoder().decode(WiezenGame.self, from: $0) } ?? WiezenGame()
    }
}
