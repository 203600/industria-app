import Foundation

/// How many play a bid: one or two against the others, or everyone who bid it for themselves.
enum Side { case alone, pair, each }

/// Kleurenwiezen, where the bids name a suit and more tricks, or plain wiezen with the turned-up card.
enum WiezenKind: String, Codable, CaseIterable {
    case colour, plain

    var label: String {
        self == .colour ? t("Kleurenwiezen", "Kleurenwiezen", "À la couleur") : t("Plain wiezen", "Gewoon wiezen", "Classique")
    }
}

/// The bids. Wiezen.kt has the same rules.
enum Bid: String, Codable, CaseIterable {
    case ask, solo, abondance, smallMisere, piccolo, misere, openMisere, troel, solo13, slim

    var side: Side {
        switch self {
        case .ask, .troel: return .pair
        case .solo, .abondance, .solo13, .slim: return .alone
        default: return .each
        }
    }

    /// The tricks that can be bid, when there is a choice.
    func levels(_ kind: WiezenKind) -> [Int] {
        switch self {
        case .ask where kind == .colour: return Array(8...13)
        case .solo where kind == .colour: return Array(5...8)
        case .abondance: return Array(9...12)
        default: return []
        }
    }

    /// The points depend on how many tricks were won.
    func countsTricks(_ kind: WiezenKind) -> Bool { self == .ask || self == .solo || (self == .troel && kind == .plain) }

    /// The fewest tricks that make the bid.
    func minimum(_ kind: WiezenKind) -> Int { levels(kind).first ?? (self == .solo ? 5 : 8) }

    static func all(_ kind: WiezenKind) -> [Bid] {
        let other: [Bid] = kind == .plain ? [.smallMisere, .piccolo] : [.solo13]
        return allCases.filter { !other.contains($0) }
    }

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
        case .solo13: return "Solo"
        case .slim: return t("Solo slim", "Solo slim", "Solo chelem")
        }
    }

    /// The name of the points for this bid.
    func key(_ kind: WiezenKind, _ level: Int) -> String {
        (kind == .plain ? "plain." : "") + rawValue + (levels(kind).isEmpty ? "" : "\(level)")
    }
}

/// One deal. `tricks` counts for asking, playing alone and troel. `won` holds the players who made any other bid.
struct WiezenRound: Codable, Equatable {
    var bid = Bid.ask
    var level = 8
    var players: [Int] = []
    var tricks = 8
    var won: Set<Int> = []
    var doubled = false
    var kind = WiezenKind.colour

    static let troelAll = "troelAll"

    /// Common lists of points. Every group has its own, so the student can change them. Those for
    /// kleurenwiezen are from pagat.com, those for plain wiezen from Stay & Play's rules, per opponent.
    static let defaults: [(key: String, value: Int)] = [
        ("ask8", 8), ("ask9", 11), ("ask10", 14), ("ask11", 17), ("ask12", 20), ("ask13", 30), ("askShort", 3),
        ("solo5", 3), ("solo6", 4), ("solo7", 5), ("solo8", 7), ("soloShort", 1),
        ("abondance9", 10), ("abondance10", 15), ("abondance11", 20), ("abondance12", 30),
        ("smallMisere", 6), ("piccolo", 8), ("misere", 12), ("openMisere", 24),
        ("troel", 16), (troelAll, 30), ("slim", 60),
        ("plain.ask", 2), ("plain.ask.over", 1), ("plain.ask.all", 14), ("plain.ask.failed", 4), ("plain.ask.short", 2),
        ("plain.solo", 2), ("plain.solo.over", 1), ("plain.solo.failed", 2), ("plain.solo.short", 2),
        ("plain.troel", 4), ("plain.troel.over", 2), ("plain.troel.all", 28), ("plain.troel.failed", 8), ("plain.troel.short", 4),
        ("plain.abondance9", 5), ("plain.abondance10", 6), ("plain.abondance11", 8), ("plain.abondance12", 9),
        ("plain.misere", 7), ("plain.openMisere", 14), ("plain.solo13", 25), ("plain.slim", 30),
    ]

    static func defaults(_ kind: WiezenKind) -> [(key: String, value: Int)] {
        defaults.filter { $0.key.hasPrefix("plain.") == (kind == .plain) }
    }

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
        if kind == .plain, bid.countsTricks(kind) {
            let key = bid.key(kind, 0)
            let extra = tricks - bid.minimum(kind)
            if extra < 0 {
                pay(players, -(value("\(key).failed") - extra * value("\(key).short")))
            } else if tricks == 13, bid.side == .pair {
                pay(players, value("\(key).all"))
            } else {
                pay(players, value(key) + extra * value("\(key).over"))
            }
        } else if bid.countsTricks(kind) {
            pay(players, tricks >= level ? value(bid.key(kind, min(tricks, bid.levels(kind).last!)))
                : -(value(bid.key(kind, level)) + (level - tricks) * value("\(bid.rawValue)Short")))
        } else if bid == .troel {
            pay(players, tricks == 13 ? value(Self.troelAll) : tricks >= 8 ? value(bid.rawValue) : -value(bid.rawValue))
        } else {
            for player in players { pay([player], value(bid.key(kind, level)) * (won.contains(player) ? 1 : -1)) }
        }
        return total.map { doubled ? $0 * 2 : $0 }
    }

    static func label(_ key: String) -> String {
        if key == troelAll { return t("Troel, all 13 tricks", "Troel, alle 13 slagen", "Troel, les 13 plis") }
        let kind: WiezenKind = key.hasPrefix("plain.") ? .plain : .colour
        for bid in Bid.all(kind) {
            let levels = bid.levels(kind)
            if levels.isEmpty, bid.key(kind, 0) == key { return bid.label }
            if let level = levels.first(where: { bid.key(kind, $0) == key }) { return "\(bid.label) \(level)" }
            if key == "\(bid.rawValue)Short" || key == "plain.\(bid.rawValue).short" { return bid.label + t(", per trick short", ", per slag te kort", ", par pli manquant") }
            if key == "plain.\(bid.rawValue).over" { return bid.label + t(", per extra trick", ", per overslag", ", par pli en plus") }
            if key == "plain.\(bid.rawValue).all" { return bid.label + t(", all 13 tricks", ", alle 13 slagen", ", les 13 plis") }
            if key == "plain.\(bid.rawValue).failed" { return bid.label + t(", failed", ", niet gehaald", ", raté") }
        }
        return key
    }
}

/// The score sheets of both kinds of wiezen, with the same players. Kept on the phone.
struct WiezenGame: Codable, Equatable {
    /// Can hold empty names, which show as "Player 1".
    var names = ["", "", "", ""]
    var rounds: [WiezenRound] = []
    /// Only the points that the student changed.
    var points: [String: Int] = [:]
    /// The kind on screen.
    var kind = WiezenKind.colour

    /// The rounds of the kind on screen.
    var shown: [WiezenRound] { rounds.filter { $0.kind == kind } }

    func name(_ player: Int) -> String {
        let name = names[player].trimmingCharacters(in: .whitespaces)
        return name.isEmpty ? t("Player \(player + 1)", "Speler \(player + 1)", "Joueur \(player + 1)") : name
    }

    var totals: [Int] {
        shown.map { $0.score(points) }.reduce([0, 0, 0, 0]) { sum, score in zip(sum, score).map(+) }
    }

    static func read(_ data: Data?) -> WiezenGame {
        data.flatMap { try? JSONDecoder().decode(WiezenGame.self, from: $0) } ?? WiezenGame()
    }
}
