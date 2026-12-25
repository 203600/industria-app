import SwiftUI

private func signed(_ points: Int) -> String { points > 0 ? "+\(points)" : points < 0 ? "−\(-points)" : "0" }

struct WiezenView: View {
    @AppStorage("wiezen") private var saved: Data?
    @State private var adding = false
    @State private var editing = false
    @State private var asking = false

    private var game: WiezenGame { WiezenGame.read(saved) }

    private func save(_ change: (inout WiezenGame) -> Void) {
        var next = game
        change(&next)
        saved = try? JSONEncoder().encode(next)
    }

    var body: some View {
        let game = game
        List {
            Section {
                HStack {
                    ForEach(0..<4, id: \.self) { player in
                        VStack {
                            Text(game.name(player)).lineLimit(1)
                            Text(signed(game.totals[player])).font(.title2.bold())
                        }
                        .frame(maxWidth: .infinity).accessibilityElement(children: .combine)
                    }
                }
                .foregroundStyle(.white).listRowBackground(Color.banner)
            }
            Section {
                Button(t("Add a round", "Ronde toevoegen", "Ajouter une manche"), systemImage: "plus") { adding = true }
                Button(t("Names and points", "Namen en punten", "Noms et points"), systemImage: "person.2") { editing = true }
                if !game.rounds.isEmpty {
                    Button(t("New game", "Nieuw spel", "Nouvelle partie"), systemImage: "arrow.counterclockwise") { asking = true }
                }
            }
            Section {
                ForEach(game.rounds.indices.reversed(), id: \.self) { row(game, $0) }
            } footer: {
                Text(game.rounds.isEmpty
                     ? t("No rounds yet. Tap Names and points first to fill in who plays and to check the points.", "Nog geen rondes. Tik eerst op Namen en punten om in te vullen wie speelt en de punten na te kijken.", "Pas encore de manches. Touche d'abord Noms et points pour indiquer qui joue et vérifier les valeurs.")
                     : t("Swipe a round to the left to delete it.", "Veeg een ronde naar links om ze te verwijderen.", "Balaie une manche vers la gauche pour la supprimer."))
            }
        }
        .navigationTitle("Wiezen").navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $adding) { AddRound(game: game) { round in save { $0.rounds.append(round) } } }
        .sheet(isPresented: $editing) { PointsView(game: Binding(get: { self.game }, set: { next in save { $0 = next } })) }
        .alert(t("Start a new game?", "Nieuw spel beginnen?", "Commencer une nouvelle partie ?"), isPresented: $asking) {
            Button(t("Clear rounds", "Rondes wissen", "Effacer"), role: .destructive) { save { $0.rounds = [] } }
            Button(t("Cancel", "Annuleren", "Annuler"), role: .cancel) {}
        } message: {
            Text(t("This clears all rounds. The names and points stay.", "Alle rondes worden gewist. De namen en puntentelling blijven.", "Toutes les manches sont effacées. Les noms et les valeurs restent."))
        }
    }

    private func row(_ game: WiezenGame, _ index: Int) -> some View {
        let round = game.rounds[index]
        let bid = round.bid.label + (round.bid.levels.isEmpty ? "" : " \(round.level)") + (round.doubled ? " ×2" : "")
        let score = round.score(game.points)
        return VStack(alignment: .leading, spacing: 8) {
            Text("\(index + 1). \(bid): \(round.players.map(game.name).joined(separator: ", "))")
            HStack {
                ForEach(0..<4, id: \.self) { player in
                    Text(signed(score[player])).bold().foregroundStyle(score[player] < 0 ? Color.logoRed : .primary).frame(maxWidth: .infinity)
                }
            }
        }
        .swipeActions {
            Button(t("Delete", "Verwijderen", "Supprimer"), role: .destructive) { save { $0.rounds.remove(at: index) } }
        }
    }
}

private struct AddRound: View {
    @Environment(\.dismiss) private var dismiss
    let game: WiezenGame
    let onSave: (WiezenRound) -> Void
    @State private var round = WiezenRound()

    private var complete: Bool { round.players.count == 2 || (!round.players.isEmpty && round.bid.side != .pair) }

    private var question: String {
        switch round.bid.side {
        case .pair: return t("Which two played together?", "Welke twee speelden samen?", "Quels deux jouaient ensemble ?")
        case .alone: return t("Who played?", "Wie speelde?", "Qui jouait ?")
        case .each: return t("Who bid this? More than one is possible.", "Wie bood dit? Meer dan één kan.", "Qui l'a annoncé ? Plusieurs, c'est possible.")
        }
    }

    private func toggle(_ player: Int) {
        // A bid counts as made until the student says otherwise.
        round.won.insert(player)
        if let index = round.players.firstIndex(of: player) {
            round.players.remove(at: index)
        } else {
            switch round.bid.side {
            case .alone: round.players = [player]
            case .pair: round.players = Array(round.players.suffix(1)) + [player]
            case .each: round.players.append(player)
            }
        }
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(t("Bid", "Bod", "Annonce"), selection: $round.bid) { ForEach(Bid.allCases, id: \.self) { Text($0.label) } }
                    if !round.bid.levels.isEmpty {
                        Picker(t("Tricks bid", "Geboden slagen", "Plis annoncés"), selection: $round.level) { ForEach(round.bid.levels, id: \.self) { Text("\($0)") } }
                    }
                }
                Section(question) {
                    ForEach(0..<4, id: \.self) { player in
                        Button { toggle(player) } label: {
                            HStack {
                                Text(game.name(player)).foregroundStyle(Color.primary)
                                Spacer()
                                if round.players.contains(player) { Image(systemName: "checkmark").accessibilityHidden(true) }
                            }
                        }
                        .accessibilityAddTraits(round.players.contains(player) ? .isSelected : [])
                    }
                }
                Section(t("Result", "Resultaat", "Résultat")) {
                    if round.bid.countsTricks {
                        Stepper(t("Tricks won: \(round.tricks)", "Gehaalde slagen: \(round.tricks)", "Plis gagnés : \(round.tricks)"), value: $round.tricks, in: 0...13)
                    } else if round.bid == .troel {
                        Picker(t("Result", "Resultaat", "Résultat"), selection: $round.tricks) {
                            Text(t("Made", "Gehaald", "Réussi")).tag(8)
                            Text(t("All 13 tricks", "Alle 13 slagen", "Les 13 plis")).tag(13)
                            Text(t("Failed", "Niet gehaald", "Raté")).tag(0)
                        }
                    } else {
                        ForEach(round.players.sorted(), id: \.self) { player in
                            Toggle(t("\(game.name(player)) made it", "\(game.name(player)) haalde het", "\(game.name(player)) a réussi"), isOn: Binding(
                                get: { round.won.contains(player) },
                                set: { made in round.won = made ? round.won.union([player]) : round.won.subtracting([player]) }))
                        }
                    }
                    Toggle(t("Double points", "Dubbele punten", "Points doublés"), isOn: $round.doubled)
                    if complete {
                        let score = round.score(game.points)
                        Text((0..<4).map { "\(game.name($0)) \(signed(score[$0]))" }.joined(separator: "   ")).bold()
                    }
                }
            }
            .onChange(of: round.bid) { _, bid in round = WiezenRound(bid: bid, level: bid.levels.first ?? 0, tricks: bid.levels.first ?? 8, doubled: round.doubled) }
            .onChange(of: round.level) { _, level in if !round.bid.levels.isEmpty { round.tricks = level } }
            .navigationTitle(t("Add a round", "Ronde toevoegen", "Ajouter une manche")).navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(t("Cancel", "Annuleren", "Annuler")) { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button(t("Save", "Bewaren", "Enregistrer")) {
                        round.players.sort()
                        round.won.formIntersection(round.players)
                        onSave(round)
                        dismiss()
                    }
                    .disabled(!complete)
                }
            }
        }
    }
}

private struct PointsView: View {
    @Environment(\.dismiss) private var dismiss
    @Binding var game: WiezenGame

    var body: some View {
        NavigationStack {
            Form {
                Section(t("Players", "Spelers", "Joueurs")) {
                    ForEach(0..<4, id: \.self) { player in
                        TextField(t("Player \(player + 1)", "Speler \(player + 1)", "Joueur \(player + 1)"), text: Binding(
                            get: { game.names[player] }, set: { game.names[player] = String($0.prefix(12)) }))
                    }
                }
                Section {
                    ForEach(WiezenRound.defaults, id: \.key) { key, standard in
                        let value = game.points[key] ?? standard
                        Stepper("\(WiezenRound.label(key)): \(value)", value: Binding(get: { value }, set: { game.points[key] = $0 }), in: 0...200)
                    }
                    if !game.points.isEmpty {
                        Button(t("Back to the usual points", "Terug naar de gewone punten", "Revenir aux valeurs habituelles")) { game.points = [:] }
                    }
                } header: {
                    Text(t("Points", "Punten", "Valeurs"))
                } footer: {
                    Text(t("What each opponent pays. Changing these also changes the rounds you already played.", "Wat elke tegenstander betaalt. Als je dit aanpast, veranderen ook de rondes die je al speelde.", "Ce que paie chaque adversaire. Un changement modifie aussi les manches déjà jouées."))
                }
            }
            .navigationTitle(t("Names and points", "Namen en punten", "Noms et points")).navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(t("Done", "Klaar", "OK")) { dismiss() } } }
        }
    }
}
