import SwiftUI

struct UndercoverView: View {
    @Environment(AppModel.self) private var model
    /// The word is on screen. Starts hidden again for each player.
    @State private var open = false

    private func player(_ index: Int) -> String { t("Player \(index + 1)", "Speler \(index + 1)", "Joueur \(index + 1)") }

    private func start() {
        let setup = model.undercoverSetup
        let names = setup.names.enumerated().map { index, name in
            let name = name.trimmingCharacters(in: .whitespaces)
            return name.isEmpty ? player(index) : name
        }
        let game = Undercover.start(names, undercovers: setup.undercovers, white: setup.white, used: setup.used)
        model.undercoverSetup.used.formUnion([game.word, game.undercoverWord])
        open = false
        model.undercover = game
    }

    var body: some View {
        Group {
            if let game = model.undercover {
                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        if game.showing < game.names.count { showWord(game) }
                        else if let player = game.revealed { revealed(game, player) }
                        else if let civilians = game.civiliansWon { end(game, civilians) }
                        else { vote(game) }
                    }
                    .padding(16)
                }
                .background(Color.page)
            } else {
                setup
            }
        }
        .navigationTitle("Undercover").navigationBarTitleDisplayMode(.inline)
    }

    // MARK: Before the game

    private func change(_ change: (inout UndercoverSetup) -> Void) {
        change(&model.undercoverSetup)
        let setup = model.undercoverSetup
        model.undercoverSetup.undercovers = min(max(setup.undercovers, 1), Undercover.most(setup.names.count, white: setup.white))
    }

    private var setup: some View {
        let setup = model.undercoverSetup
        return Form {
            Section {
                Stepper(t("Players: \(setup.names.count)", "Spelers: \(setup.names.count)", "Joueurs : \(setup.names.count)"), value: Binding(
                    get: { setup.names.count },
                    set: { count in change { old in old.names = (0..<count).map { $0 < old.names.count ? old.names[$0] : "" } } }), in: (setup.white ? 5 : 3)...12)
                Stepper("Undercovers: \(setup.undercovers)", value: Binding(get: { setup.undercovers }, set: { count in change { $0.undercovers = count } }),
                        in: 1...Undercover.most(setup.names.count, white: setup.white))
                if setup.names.count >= 5 {
                    Toggle(isOn: Binding(get: { setup.white }, set: { white in change { $0.white = white } })) {
                        Text("Mr. White")
                        Text(t("Gets no word at all and has to bluff", "Krijgt geen woord en moet bluffen", "Ne reçoit aucun mot et doit bluffer"))
                    }
                }
                Button(t("Start", "Starten", "Commencer"), action: start).bold()
            } header: {
                Text(t(
                    "Everyone secretly gets the same word, but the undercover gets one that looks like it. In turn, say one thing about your word. Then vote together on who to throw out.",
                    "Iedereen krijgt stiekem hetzelfde woord, maar de undercover krijgt er een dat erop lijkt. Zeg om de beurt iets over je woord. Stem daarna samen wie eruit gaat.",
                    "Tout le monde reçoit en secret le même mot, mais l'undercover en reçoit un qui y ressemble. Chacun dit une chose sur son mot. Votez ensuite pour éliminer quelqu'un."
                )).font(.body).textCase(nil).foregroundStyle(Color.primary)
            }
            Section(t("Names", "Namen", "Noms")) {
                ForEach(setup.names.indices, id: \.self) { index in
                    TextField(player(index), text: Binding(
                        get: { index < model.undercoverSetup.names.count ? model.undercoverSetup.names[index] : "" },
                        set: { text in if index < model.undercoverSetup.names.count { model.undercoverSetup.names[index] = String(text.prefix(16)) } }))
                }
            }
        }
    }

    // MARK: The game

    private func banner(_ small: String, _ large: String, _ color: Color = .navyBright) -> some View {
        VStack(spacing: 8) {
            Text(small)
            Text(large).font(.largeTitle.bold())
        }
        .multilineTextAlignment(.center).foregroundStyle(.white).padding(.vertical, 40).padding(.horizontal, 20).frame(maxWidth: .infinity)
        .background(color, in: RoundedRectangle(cornerRadius: 18))
    }

    private func main(_ label: String, _ run: @escaping () -> Void) -> some View {
        Button(action: run) { Text(label).foregroundStyle(Color(.systemBackground)).frame(maxWidth: .infinity) }.buttonStyle(.borderedProminent).controlSize(.large)
    }

    @ViewBuilder
    private func showWord(_ game: Undercover) -> some View {
        let name = game.names[game.showing]
        if open {
            let word = game.word(of: game.showing)
            banner(word == nil ? t("You have no word. Bluff!", "Je hebt geen woord. Bluf!", "Tu n'as pas de mot. Bluffe !") : t("\(name), your word is", "\(name), je woord is", "\(name), ton mot est"),
                   word ?? Role.mrWhite.label, .logoRed)
            main(t("Hide it and pass on", "Verbergen en doorgeven", "Cacher et passer")) {
                open = false
                model.undercover?.showing += 1
            }
        } else {
            banner(t("Give the phone to", "Geef de gsm aan", "Donne le téléphone à"), name)
            main(t("Show my word", "Toon mijn woord", "Montrer mon mot")) { open = true }
        }
    }

    @ViewBuilder
    private func vote(_ game: Undercover) -> some View {
        let left = game.alive.filter { game.roles[$0] != .civilian }.count
        banner(t("Say something about your word. Starts:", "Zeg iets over je woord. Begint:", "Dites une chose sur votre mot. Commence :"), game.names[game.starter])
        Text(t("Still hidden: \(left). Then vote and tap who has to leave.", "Nog verborgen: \(left). Stem daarna en tik op wie eruit moet.", "Encore cachés : \(left). Votez ensuite et touchez qui doit partir."))
        ForEach(game.names.indices, id: \.self) { index in
            if game.out.contains(index) {
                Text("\(game.names[index]): \(game.roles[index].label)").foregroundStyle(.secondary)
            } else {
                Button { model.undercover?.voteOut(index) } label: { Text(game.names[index]).frame(maxWidth: .infinity) }.buttonStyle(.bordered).controlSize(.large)
            }
        }
        Button(t("Stop this game", "Dit spel stoppen", "Arrêter cette partie")) { model.undercover = nil }
    }

    @ViewBuilder
    private func revealed(_ game: Undercover, _ player: Int) -> some View {
        let role = game.roles[player], name = game.names[player]
        banner(t("\(name) was", "\(name) was", "\(name) était"), role.label, role == .civilian ? .navyBright : .logoRed)
        if role == .mrWhite {
            Text(t("Mr. White may guess the word of the civilians. Was it right?", "Mr. White mag het woord van de burgers raden. Was het juist?", "Mr. White peut deviner le mot des civils. C'était juste ?"))
            HStack(spacing: 10) {
                main(t("Yes", "Ja", "Oui")) { model.undercover?.whiteGuessed = true; model.undercover?.revealed = nil }
                main(t("No", "Nee", "Non")) { model.undercover?.revealed = nil }
            }
        } else {
            main(t("Go on", "Verder", "Continuer")) { model.undercover?.revealed = nil }
        }
    }

    @ViewBuilder
    private func end(_ game: Undercover, _ civilians: Bool) -> some View {
        let others = game.alive.filter { game.roles[$0] != .civilian }.map { game.names[$0] }.joined(separator: ", ")
        banner(t("Won by", "Gewonnen door", "Gagné par"), game.whiteGuessed ? "Mr. White" : civilians ? t("The civilians", "De burgers", "Les civils") : others, civilians ? .navyBright : .logoRed)
        Text(t("The words were \(game.word) and \(game.undercoverWord).", "De woorden waren \(game.word) en \(game.undercoverWord).", "Les mots étaient \(game.word) et \(game.undercoverWord).")).bold()
        ForEach(game.names.indices, id: \.self) { Text("\(game.names[$0]): \(game.roles[$0].label)") }
        main(t("Play again", "Nog eens", "Rejouer"), start)
        Button(t("Change the players", "Spelers aanpassen", "Changer les joueurs")) { model.undercover = nil }
    }
}
