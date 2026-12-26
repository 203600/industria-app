import SwiftUI

/// What each player bid and won in one round.
struct PoepenRound: Codable, Equatable {
    var bids: [Int]
    var won: [Int]
}

/// The score sheet of Oh Hell, called boerenbridge or poepen in Dutch: everyone bids how many tricks
/// they will win, and only an exact bid pays. The usual points come from Stay & Play's rules.
/// Poepen.kt has the same rules.
struct PoepenGame: Codable, Equatable {
    var names = Array(repeating: "", count: 4)
    /// The most cards that anyone gets in a round.
    var most = 8
    /// Starts with the most cards and goes down first, instead of up.
    var down = false
    var exact = 10
    var perTrick = 2
    var perMiss = 2
    var started = false
    var rounds: [PoepenRound] = []
    /// The bids of the round that is being played, or nil while the players still bid.
    var bids: [Int]?

    var players: Int { names.count }

    static func cards(_ most: Int, down: Bool) -> [Int] {
        down ? Array((1...most).reversed()) + Array(1...most) : Array(1...most) + Array((1..<most).reversed())
    }

    /// The number of cards in every round.
    var cards: [Int] { Self.cards(most, down: down) }
    var finished: Bool { rounds.count >= cards.count }
    var hand: Int { cards[rounds.count] }

    /// The dealer moves one place every round.
    var dealer: Int { rounds.count % players }

    /// The players in the order in which they bid. The dealer is last.
    var order: [Int] { (0..<players).map { (dealer + 1 + $0) % players } }

    func name(_ player: Int) -> String {
        let name = names[player].trimmingCharacters(in: .whitespaces)
        return name.isEmpty ? t("Player \(player + 1)", "Speler \(player + 1)", "Joueur \(player + 1)") : name
    }

    /// The bids may not add up to the number of tricks, so that someone always fails.
    func allowed(_ bids: [Int]) -> Bool { bids.reduce(0, +) != hand }

    func score(_ round: PoepenRound) -> [Int] {
        zip(round.bids, round.won).map { bid, won in bid == won ? exact + won * perTrick : -abs(bid - won) * perMiss }
    }

    var totals: [Int] { rounds.map(score).reduce(Array(repeating: 0, count: players)) { zip($0, $1).map(+) } }

    mutating func finish(_ won: [Int]) {
        guard let bids else { return }
        rounds.append(PoepenRound(bids: bids, won: won))
        self.bids = nil
    }

    /// Goes back one step: to the bids of this round, or to the tricks of the last one.
    mutating func undo() {
        if bids != nil { bids = nil } else if let last = rounds.popLast() { bids = last.bids } else { started = false }
    }

    mutating func resize(_ players: Int) {
        names = (0..<players).map { $0 < names.count ? names[$0] : "" }
        most = min(most, Self.most(for: players))
    }

    /// One card is left over to turn up for trumps.
    static func most(for players: Int) -> Int { 51 / players }

    static func read(_ data: Data?) -> PoepenGame { data.flatMap { try? JSONDecoder().decode(PoepenGame.self, from: $0) } ?? PoepenGame() }
}

private func signed(_ points: Int) -> String { points > 0 ? "+\(points)" : points < 0 ? "−\(-points)" : "0" }

struct PoepenView: View {
    @AppStorage("poepen") private var saved: Data?
    @State private var asking = false

    private var game: PoepenGame { PoepenGame.read(saved) }

    private func save(_ change: (inout PoepenGame) -> Void) {
        var next = game
        change(&next)
        saved = try? JSONEncoder().encode(next)
    }

    private func binding<Value>(_ path: WritableKeyPath<PoepenGame, Value>) -> Binding<Value> {
        Binding(get: { game[keyPath: path] }, set: { value in save { $0[keyPath: path] = value } })
    }

    var body: some View {
        Group { if game.started { play(game) } else { setup(game) } }
            .navigationTitle(t("Oh Hell", "Boerenbridge", "L'ascenseur")).navigationBarTitleDisplayMode(.inline)
            .alert(t("Start a new game?", "Nieuw spel beginnen?", "Commencer une nouvelle partie ?"), isPresented: $asking) {
                Button(t("Clear rounds", "Rondes wissen", "Effacer"), role: .destructive) { save { $0.started = false; $0.rounds = []; $0.bids = nil } }
                Button(t("Cancel", "Annuleren", "Annuler"), role: .cancel) {}
            } message: {
                Text(t("This clears all rounds. The names and points stay.", "Alle rondes worden gewist. De namen en puntentelling blijven.", "Toutes les manches sont effacées. Les noms et les valeurs restent."))
            }
    }

    private func setup(_ game: PoepenGame) -> some View {
        func order(_ down: Bool) -> String {
            let cards = PoepenGame.cards(game.most, down: down)
            return "\(cards[0]), \(cards[1]) … \(cards.last!)"
        }
        return Form {
            Section {
                Stepper(t("Players: \(game.players)", "Spelers: \(game.players)", "Joueurs : \(game.players)"),
                        value: Binding(get: { game.players }, set: { count in save { $0.resize(count) } }), in: 3...8)
                Stepper(t("Most cards per player: \(game.most)", "Meeste kaarten per speler: \(game.most)", "Maximum de cartes par joueur : \(game.most)"),
                        value: binding(\.most), in: 2...PoepenGame.most(for: game.players))
                Picker(t("Order of the rounds", "Volgorde van de rondes", "Ordre des manches"), selection: binding(\.down)) {
                    Text(order(false)).tag(false)
                    Text(order(true)).tag(true)
                }
                .pickerStyle(.segmented)
                Button(t("Start", "Starten", "Commencer")) { save { $0.started = true } }.bold()
            } header: {
                Text(t(
                    "Everyone says how many tricks they will win. Only an exact guess pays. The card that is turned up decides the trumps.",
                    "Iedereen zegt hoeveel slagen die gaat halen. Alleen wie het precies juist heeft, krijgt punten. De omgedraaide kaart bepaalt de troef.",
                    "Chacun annonce combien de plis il va faire. Seule une annonce exacte rapporte des points. La carte retournée donne l'atout."
                )).font(.body).textCase(nil).foregroundStyle(Color.primary)
            } footer: {
                Text(t("\(game.cards.count) rounds", "\(game.cards.count) rondes", "\(game.cards.count) manches"))
            }
            Section(t("Names", "Namen", "Noms")) {
                ForEach(game.names.indices, id: \.self) { index in
                    TextField(t("Player \(index + 1)", "Speler \(index + 1)", "Joueur \(index + 1)"), text: Binding(
                        get: { index < self.game.names.count ? self.game.names[index] : "" },
                        set: { text in save { if index < $0.names.count { $0.names[index] = String(text.prefix(12)) } } }))
                }
            }
            Section(t("Points", "Punten", "Points")) {
                Stepper(t("Exact guess: \(game.exact)", "Juist voorspeld: \(game.exact)", "Annonce exacte : \(game.exact)"), value: binding(\.exact), in: 0...50)
                Stepper(t("Extra per trick won: \(game.perTrick)", "Extra per gehaalde slag: \(game.perTrick)", "En plus par pli gagné : \(game.perTrick)"), value: binding(\.perTrick), in: 0...20)
                Stepper(t("Lost per trick off: \(game.perMiss)", "Verlies per slag ernaast: \(game.perMiss)", "Perdu par pli d'écart : \(game.perMiss)"), value: binding(\.perMiss), in: 0...20)
            }
        }
    }

    private func play(_ game: PoepenGame) -> some View {
        let totals = game.totals, best = totals.max() ?? 0
        return List {
            if !game.finished {
                // Each step starts again: from nothing for the bids, and from the bids for the tricks.
                RoundEntry(game: game) { values in save { if $0.bids == nil { $0.bids = values } else { $0.finish(values) } } }
                    .id("\(game.rounds.count) \(game.bids == nil)")
            }
            Section {
                if game.finished {
                    let winners = totals.indices.filter { totals[$0] == best }.map(game.name).joined(separator: ", ")
                    Text(t("Won by \(winners)", "Gewonnen door \(winners)", "Gagné par \(winners)")).font(.title2.bold())
                }
                ForEach(totals.indices.sorted { (-totals[$0], $0) < (-totals[$1], $1) }, id: \.self) { player in
                    HStack {
                        Text(game.name(player))
                        Spacer()
                        Text("\(totals[player])".replacingOccurrences(of: "-", with: "−")).bold()
                    }
                    .accessibilityElement(children: .combine)
                }
            }
            .foregroundStyle(.white).listRowBackground(Color.banner)
            Section {
                Button(t("Step back", "Stap terug", "Étape précédente"), systemImage: "arrow.uturn.backward") { save { $0.undo() } }
                Button(t("New game", "Nieuw spel", "Nouvelle partie"), systemImage: "arrow.counterclockwise") { asking = true }
            }
            ForEach(game.rounds.indices.reversed(), id: \.self) { index in
                let round = game.rounds[index], score = game.score(round)
                Section(t("Round \(index + 1), cards: \(game.cards[index])", "Ronde \(index + 1), kaarten: \(game.cards[index])", "Manche \(index + 1), cartes : \(game.cards[index])")) {
                    ForEach(game.names.indices, id: \.self) { player in
                        HStack {
                            Text(game.name(player)).frame(maxWidth: .infinity, alignment: .leading)
                            Text(t("\(round.won[player]) of \(round.bids[player])", "\(round.won[player]) van \(round.bids[player])", "\(round.won[player]) sur \(round.bids[player])"))
                            Text(signed(score[player])).bold().foregroundStyle(score[player] < 0 ? Color.logoRed : .primary).frame(maxWidth: .infinity, alignment: .trailing)
                        }
                    }
                }
            }
        }
    }
}

private struct RoundEntry: View {
    let game: PoepenGame
    let onSave: ([Int]) -> Void
    @State private var values: [Int]

    init(game: PoepenGame, onSave: @escaping ([Int]) -> Void) {
        self.game = game
        self.onSave = onSave
        _values = State(initialValue: game.bids ?? Array(repeating: 0, count: game.players))
    }

    private func note(_ player: Int) -> String {
        [player == game.dealer ? t("Dealer", "Deler", "Donneur") : nil, game.bids.map { t("Bid \($0[player])", "Zei \($0[player])", "Annonce \($0[player])") }]
            .compactMap { $0 }.joined(separator: ", ")
    }

    var body: some View {
        let bidding = game.bids == nil, hand = game.hand, sum = values.reduce(0, +)
        let ready = bidding ? game.allowed(values) : sum == hand
        let dealer = game.name(game.dealer)
        Section {
            VStack(alignment: .leading, spacing: 4) {
                Text(t("Round \(game.rounds.count + 1) of \(game.cards.count)", "Ronde \(game.rounds.count + 1) van \(game.cards.count)", "Manche \(game.rounds.count + 1) sur \(game.cards.count)")).foregroundStyle(.secondary)
                Text(hand == 1 ? t("1 card each", "Elk 1 kaart", "1 carte chacun") : t("\(hand) cards each", "Elk \(hand) kaarten", "\(hand) cartes chacun")).font(.title2.bold())
                Text(bidding ? t("How many tricks does everyone bid?", "Hoeveel slagen zegt iedereen?", "Combien de plis chacun annonce-t-il ?") : t("How many tricks did everyone win?", "Hoeveel slagen haalde iedereen?", "Combien de plis chacun a-t-il gagnés ?"))
            }
            ForEach(game.order, id: \.self) { player in
                Stepper(value: $values[player], in: 0...hand) {
                    HStack {
                        VStack(alignment: .leading) {
                            Text(game.name(player))
                            if !note(player).isEmpty { Text(note(player)).font(.caption).foregroundStyle(.secondary) }
                        }
                        Spacer()
                        Text("\(values[player])").font(.title3.bold())
                    }
                }
            }
            Text(!bidding ? t("Won together: \(sum) of \(hand)", "Samen gehaald: \(sum) van \(hand)", "Gagné ensemble : \(sum) sur \(hand)")
                 : ready ? t("Bid together: \(sum) of \(hand)", "Samen gezegd: \(sum) van \(hand)", "Annoncé ensemble : \(sum) sur \(hand)")
                 : t("Together that is exactly \(hand). \(dealer) deals and has to bid something else.", "Samen is dat precies \(hand). \(dealer) deelt en moet iets anders zeggen.", "Ensemble, ça fait exactement \(hand). \(dealer) donne et doit annoncer autre chose."))
                .foregroundStyle(ready ? Color.secondary : .logoRed)
            Button(bidding ? t("Play this round", "Deze ronde spelen", "Jouer cette manche") : t("Save round", "Ronde bewaren", "Enregistrer la manche")) { onSave(values) }.bold().disabled(!ready)
        }
    }
}
