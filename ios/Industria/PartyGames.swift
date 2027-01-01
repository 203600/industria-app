import SwiftUI

func playerName(_ names: [String], _ index: Int) -> String {
    let name = index < names.count ? names[index].trimmingCharacters(in: .whitespaces) : ""
    return name.isEmpty ? t("Player \(index + 1)", "Speler \(index + 1)", "Joueur \(index + 1)") : name
}

/// The names of the first `count` players.
struct NameFields: View {
    @Environment(AppModel.self) private var model
    let count: Int

    var body: some View {
        ForEach(0..<count, id: \.self) { index in
            TextField(playerName([], index), text: Binding(
                get: { index < model.partyNames.count ? model.partyNames[index] : "" },
                set: { text in
                    while model.partyNames.count <= index { model.partyNames.append("") }
                    model.partyNames[index] = String(text.prefix(16))
                }))
        }
    }
}

/// How many play and their names, for a form, with the button to start before the names, so that nobody has to fill them in first.
struct PlayerNames: View {
    @Environment(AppModel.self) private var model
    let explanation: String
    let start: ([String]) -> Void

    var body: some View {
        let names = model.partyNames
        Section {
            Stepper(t("Players: \(names.count)", "Spelers: \(names.count)", "Joueurs : \(names.count)"), value: Binding(
                get: { names.count },
                set: { count in model.partyNames = (0..<count).map { $0 < names.count ? names[$0] : "" } }), in: 2...16)
            Button(t("Start", "Starten", "Commencer")) {
                start(names.indices.map { playerName(names, $0) })
            }
            .bold()
        } header: {
            Text(explanation).font(.body).textCase(nil).foregroundStyle(Color.primary)
        }
        Section(t("Names", "Namen", "Noms")) {
            NameFields(count: names.count)
        }
    }
}

private struct WideButton: View {
    let label: String
    let run: () -> Void

    var body: some View {
        Button(action: run) { Text(label).foregroundStyle(Color(.systemBackground)).frame(maxWidth: .infinity) }.buttonStyle(.borderedProminent).controlSize(.large)
    }
}

private extension View {
    /// Everyone thinks for a while without touching the screen.
    func keepsScreenOn(_ on: Bool) -> some View {
        onChange(of: on, initial: true) { UIApplication.shared.isIdleTimerDisabled = on }
            .onDisappear { UIApplication.shared.isIdleTimerDisabled = false }
    }
}

// MARK: Pimpampet

struct PimpampetView: View {
    @Environment(AppModel.self) private var model
    /// How far the disc has turned, in degrees. The letter at the top counts.
    @State private var turned = 0.0
    /// The letter that the disc is turning to.
    @State private var coming: Character?

    var body: some View {
        Group {
            if let game = model.pimpampet {
                ScrollView {
                    VStack(spacing: 14) {
                        if let winner = game.winner { end(game, winner) } else { play(game) }
                    }
                    .padding(16)
                }
                .background(Color.page)
            } else {
                Form {
                    PlayerNames(explanation: t(
                        "Read the question and spin the disc. Whoever first calls out an answer that starts with the letter, gets the card. The first with \(Pimpampet.goal) cards wins.",
                        "Lees de vraag voor en draai aan de schijf. Wie het eerst een antwoord roept dat met de letter begint, krijgt de kaart. Wie het eerst \(Pimpampet.goal) kaarten heeft, wint.",
                        "Lisez la question et faites tourner le disque. Le premier qui crie une réponse commençant par la lettre reçoit la carte. Le premier à \(Pimpampet.goal) cartes gagne."
                    )) { model.pimpampet = Pimpampet($0) }
                }
            }
        }
        .navigationTitle(pimpampetName).navigationBarTitleDisplayMode(.inline)
        .keepsScreenOn(model.pimpampet != nil)
        .onAppear {
            let game = model.pimpampet, letters = Pimpampet.letters
            if let letter = game?.letter ?? game?.lastLetter, let index = letters.firstIndex(of: letter) { turned = -Self.step(letters) * Double(index) }
        }
        .task(id: coming) { await spin() }
    }

    private static func step(_ letters: [Character]) -> Double { 360 / Double(letters.count) }

    private func top(_ letters: [Character]) -> Character {
        let index = Int((-turned / Self.step(letters)).rounded()) % letters.count
        return letters[(index + letters.count) % letters.count]
    }

    private func spin() async {
        guard let letter = coming else { return }
        let letters = Pimpampet.letters, from = turned, start = Date(), length = 2.6
        let way = (turned + Self.step(letters) * Double(letters.firstIndex(of: letter) ?? 0)).truncatingRemainder(dividingBy: 360)
        let to = from - (way < 0 ? way + 360 : way) - 3 * 360
        let tick = UIImpactFeedbackGenerator(style: .light)
        var passed = 0.0, last = top(letters)
        while passed < 1 {
            guard (try? await Task.sleep(for: .milliseconds(16))) != nil else { return }
            passed = min(Date().timeIntervalSince(start) / length, 1)
            turned = from + (to - from) * (1 - pow(1 - passed, 3))
            if top(letters) != last {
                last = top(letters)
                tick.impactOccurred()
            }
        }
        UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
        model.pimpampet?.letter = letter
        coming = nil
    }

    @ViewBuilder
    private func play(_ game: Pimpampet) -> some View {
        let letters = Pimpampet.letters, spinning = coming != nil
        Text(game.question).font(.title2.bold()).multilineTextAlignment(.center).foregroundStyle(.white)
            .padding(.vertical, 26).padding(.horizontal, 18).frame(maxWidth: .infinity)
            .background(Color.navyBright, in: RoundedRectangle(cornerRadius: 18))
        ZStack {
            Canvas { context, size in Self.disc(&context, size, letters) }.frame(width: 251, height: 251).rotationEffect(.degrees(turned)).accessibilityHidden(true)
            Circle().fill(.white).frame(width: 176, height: 176)
            Path { $0.move(to: CGPoint(x: 123, y: 0)); $0.addLine(to: CGPoint(x: 147, y: 0)); $0.addLine(to: CGPoint(x: 135, y: 15)); $0.closeSubpath() }.fill(Color(hex: 0xFACC15))
            Text(spinning ? String(top(letters)) : game.letter.map { String($0) } ?? "?").font(.system(size: 80, weight: .black)).foregroundStyle(Color.logoRed)
        }
        .frame(width: 270, height: 270)
        if game.letter == nil {
            WideButton(label: t("Spin", "Draaien", "Tourner")) { if coming == nil { coming = Pimpampet.letter(after: game.lastLetter) } }.disabled(spinning)
        } else {
            Text(t("Who was first?", "Wie was het eerst?", "Qui était le premier ?")).font(.headline)
        }
        LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible())], spacing: 10) {
            ForEach(game.names.indices, id: \.self) { index in
                Button { model.pimpampet?.give(index) } label: { Text("\(game.names[index]): \(game.cards[index])").frame(maxWidth: .infinity) }
                    .buttonStyle(.borderedProminent).tint(.logoRed).controlSize(.large).disabled(game.letter == nil)
            }
        }
        Button { model.pimpampet?.give(nil) } label: {
            Text(t("Nobody knows, next question", "Niemand weet iets, volgende vraag", "Personne ne sait, question suivante")).frame(maxWidth: .infinity)
        }
        .buttonStyle(.bordered).controlSize(.large).disabled(spinning)
        HStack {
            Button(t("Stop this game", "Dit spel stoppen", "Arrêter cette partie")) { model.pimpampet = nil }
            Spacer()
            undo(game)
        }
        .disabled(spinning)
    }

    @ViewBuilder
    private func undo(_ game: Pimpampet) -> some View {
        if !game.before.isEmpty { Button(t("Undo", "Ongedaan maken", "Annuler")) { model.pimpampet?.undo() } }
    }

    @ViewBuilder
    private func end(_ game: Pimpampet, _ winner: Int) -> some View {
        VStack(spacing: 8) {
            Text(t("Won by", "Gewonnen door", "Gagné par"))
            Text(game.names[winner]).font(.largeTitle.bold()).multilineTextAlignment(.center)
        }
        .foregroundStyle(.white).padding(.vertical, 40).padding(.horizontal, 20).frame(maxWidth: .infinity)
        .background(Color.logoRed, in: RoundedRectangle(cornerRadius: 18))
        ForEach(game.names.indices.sorted { game.cards[$0] > game.cards[$1] }, id: \.self) { index in
            Text("\(game.names[index]): \(game.cards[index])").frame(maxWidth: .infinity, alignment: .leading)
        }
        WideButton(label: t("Play again", "Nog eens", "Rejouer")) { model.pimpampet?.again() }
        Button { model.pimpampet = nil } label: { Text(t("Change the players", "Spelers aanpassen", "Changer les joueurs")).frame(maxWidth: .infinity) }
            .buttonStyle(.bordered).controlSize(.large)
        undo(game)
    }

    /// The letters around the edge. PimpampetScreen.kt draws the same.
    private static func disc(_ context: inout GraphicsContext, _ size: CGSize, _ letters: [Character]) {
        let r = size.width / 2, middle = CGPoint(x: r, y: r), step = Self.step(letters)
        for index in letters.indices {
            // With an odd number of letters, two of the same colour would meet.
            let color: Color = index == letters.count - 1 && index % 2 == 0 ? Color(hex: 0x64748B) : index % 2 == 0 ? .navyBright : .logoRed
            let from = -90 + step * (Double(index) - 0.5)
            let part = Path {
                $0.move(to: middle)
                $0.addArc(center: middle, radius: r, startAngle: .degrees(from), endAngle: .degrees(from + step + 0.3), clockwise: false)
                $0.closeSubpath()
            }
            context.fill(part, with: .color(color))
        }
        for (index, letter) in letters.enumerated() {
            var turned = context
            turned.translateBy(x: r, y: r)
            turned.rotate(by: .degrees(step * Double(index)))
            turned.draw(Text(String(letter)).font(.system(size: 17, weight: .bold)).foregroundStyle(.white), at: CGPoint(x: 0, y: -r * 0.84))
        }
    }
}

// MARK: Circle of Death

struct CircleView: View {
    @Environment(AppModel.self) private var model
    /// The rules that the student wrote, by the rank of the card.
    @AppStorage("circleRules") private var saved: Data?
    @State private var editing: Int?
    @State private var draft = CircleRule(title: "", text: "")

    private var changed: [Int: CircleRule] { saved.flatMap { try? JSONDecoder().decode([Int: CircleRule].self, from: $0) } ?? [:] }

    /// An empty rule, or the usual one, goes back to the usual one.
    private func save(_ rule: CircleRule?, _ rank: Int) {
        var rules = changed
        rules[rank] = rule.flatMap { $0.title.isEmpty || $0 == CircleGame.rules[rank - 1] ? nil : $0 }
        saved = try? JSONEncoder().encode(rules)
        editing = nil
    }

    var body: some View {
        let changed = self.changed
        let rules = CircleGame.rules.enumerated().map { changed[$0 + 1] ?? $1 }
        Group {
            if let game = model.circle {
                ScrollView { VStack(spacing: 14) { play(game, rules) }.padding(16) }.background(Color.page)
            } else {
                Form {
                    PlayerNames(explanation: t(
                        "Put a cup in the middle. In turn, take a card from the circle and do what it says. It works just as well with water or soft drinks, and anyone may skip a drink.",
                        "Zet een beker in het midden. Trek om de beurt een kaart uit de cirkel en doe wat erop staat. Het werkt even goed met water of fris, en iedereen mag een slok overslaan.",
                        "Posez une coupe au milieu. Chacun à son tour tire une carte du cercle et fait ce qu'elle dit. Ça marche aussi bien avec de l'eau ou un soft, et chacun peut passer une gorgée."
                    )) { model.circle = CircleGame($0) }
                    Section {
                        ForEach(1...13, id: \.self) { rank in
                            if editing == rank { edit(rank, changed[rank] != nil) } else { row(rank, rules[rank - 1]) }
                        }
                    } header: {
                        Text(t("Rules", "Regels", "Règles"))
                    } footer: {
                        Text(t("Do you play it differently? Tap a card to change its rule.", "Spelen jullie het anders? Tik op een kaart om de regel aan te passen.", "Vous jouez autrement ? Touchez une carte pour changer sa règle."))
                    }
                }
            }
        }
        .navigationTitle(circleName).navigationBarTitleDisplayMode(.inline)
        .keepsScreenOn(model.circle != nil)
    }

    private func row(_ rank: Int, _ rule: CircleRule) -> some View {
        Button {
            draft = rule
            editing = rank
        } label: {
            HStack(spacing: 12) {
                Text(PlayingCard.name(rank)).font(.title2.bold()).frame(width: 34)
                VStack(alignment: .leading) {
                    Text(rule.title).bold()
                    Text(rule.text).font(.subheadline).foregroundStyle(.secondary)
                }
            }
            .foregroundStyle(Color.primary)
        }
    }

    private func edit(_ rank: Int, _ changed: Bool) -> some View {
        let name = PlayingCard.name(rank)
        return VStack(alignment: .leading, spacing: 10) {
            Text(t("Rule for \(name)", "Regel voor \(name)", "Règle pour \(name)")).bold()
            TextField(t("Name", "Naam", "Nom"), text: $draft.title)
            TextField(t("What to do", "Wat te doen", "Que faire"), text: $draft.text, axis: .vertical)
            HStack(spacing: 16) {
                Button(t("Save", "Bewaren", "Enregistrer")) {
                    save(CircleRule(title: String(draft.title.trimmingCharacters(in: .whitespaces).prefix(30)), text: String(draft.text.trimmingCharacters(in: .whitespacesAndNewlines).prefix(200))), rank)
                }
                .bold()
                if changed { Button(t("Usual rule", "Gewone regel", "Règle habituelle")) { save(nil, rank) } }
                else { Button(t("Cancel", "Annuleren", "Annuler")) { editing = nil } }
            }
        }
        .textFieldStyle(.roundedBorder).buttonStyle(.borderless)
    }

    @ViewBuilder
    private func play(_ game: CircleGame, _ rules: [CircleRule]) -> some View {
        ZStack {
            Canvas { context, size in Self.circle(&context, size, game.circle) }
                .contentShape(Rectangle())
                .onTapGesture(coordinateSpace: .local) { point in
                    guard let place = Self.place(point, 330, game.circle) else { return }
                    UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
                    model.circle?.take(place)
                }
                .accessibilityHidden(true)
            Group { if let card = game.card { face(card) } else { Canvas { context, size in Self.cup(&context, size, game.kings) }.frame(width: 110, height: 110).accessibilityHidden(true) } }
                .allowsHitTesting(false)
        }
        .frame(width: 330, height: 330)
        if let card = game.card {
            let rule = rules[card.rank - 1]
            VStack(spacing: 6) {
                Text(game.names[game.drawer])
                Text(rule.title).font(.title.bold())
                Text(rule.text)
                if card.rank == CircleGame.king { Text(t("King \(game.kings) of 4", "Koning \(game.kings) van 4", "Roi \(game.kings) sur 4")).bold() }
            }
            .multilineTextAlignment(.center).foregroundStyle(.white).padding(18).frame(maxWidth: .infinity)
            .background(game.lastKing ? Color.logoRed : .navyBright, in: RoundedRectangle(cornerRadius: 18))
            if CircleGame.noted.contains(card.rank) {
                TextField(t("Write it down to remember it", "Schrijf het op om het te onthouden", "Note-le pour t'en souvenir"),
                          text: Binding(get: { model.circle?.notes[card]?.text ?? "" }, set: { model.circle?.note(String($0.prefix(80))) }))
                    .textFieldStyle(.roundedBorder)
            }
        }
        if !game.empty {
            let next = game.names[game.turn]
            WideButton(label: t("\(next) takes a card", "\(next) trekt een kaart", "\(next) tire une carte")) {
                UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
                model.circle?.takeAny()
            }
        }
        if game.empty || game.kings == 4 {
            Button { model.circle = CircleGame(game.names) } label: { Text(t("Play again", "Nog eens", "Rejouer")).frame(maxWidth: .infinity) }
                .buttonStyle(.bordered).controlSize(.large)
        }
        let now = Self.counting(game, rules)
        if !now.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                Text(t("Still counts", "Geldt nog", "Toujours valable")).font(.headline)
                ForEach(now, id: \.self) { Text($0) }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        Button(t("Stop this game", "Dit spel stoppen", "Arrêter cette partie")) { model.circle = nil }
    }

    /// Who is the master of what, and what the players wrote down.
    private static func counting(_ game: CircleGame, _ rules: [CircleRule]) -> [String] {
        let masters = game.masters.sorted { $0.key < $1.key }.map { "\(rules[$0.key - 1].title): \(game.names[$0.value])" }
        let notes = game.notes.filter { !$0.value.text.trimmingCharacters(in: .whitespaces).isEmpty }.sorted { ($0.key.rank, $0.key.suit) < ($1.key.rank, $1.key.suit) }
        return masters + notes.map { "\(rules[$0.key.rank - 1].title): \(game.names[$0.value.player]), \($0.value.text)" }
    }

    /// The card under the finger. A gap doesn't count, unless the next card is so close that the finger meant that one.
    static func place(_ point: CGPoint, _ size: Double, _ circle: [PlayingCard?]) -> Int? {
        let x = point.x - size / 2, y = point.y - size / 2, count = Double(circle.count)
        guard (x * x + y * y).squareRoot() >= size * 0.3 else { return nil }
        let turn = atan2(y, x) / (2 * Double.pi) + 1.25
        let at = turn.truncatingRemainder(dividingBy: 1) * count
        func far(_ index: Int) -> Double {
            let apart = abs(Double(index) - at)
            return min(apart, count - apart)
        }
        guard let nearest = circle.indices.filter({ circle[$0] != nil }).min(by: { far($0) < far($1) }), far(nearest) < 2 else { return nil }
        return nearest
    }

    private func face(_ card: PlayingCard) -> some View {
        let color = card.red ? Color.logoRed : Color(hex: 0x18181B)
        return ZStack {
            RoundedRectangle(cornerRadius: 14).fill(.white)
            RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x94A3B8))
            Text(card.sign).font(.system(size: 72))
            VStack(spacing: 0) { Text(PlayingCard.name(card.rank)); Text(card.sign) }.font(.system(size: 20, weight: .bold))
                .padding(.leading, 10).padding(.top, 8).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
        .foregroundStyle(color).frame(width: 124, height: 174)
    }

    // MARK: Drawing. CircleScreen.kt draws the same.

    private static func circle(_ context: inout GraphicsContext, _ size: CGSize, _ cards: [PlayingCard?]) {
        let w = size.width * 0.105, h = size.width * 0.155, edge = w * 0.1
        for (index, card) in cards.enumerated() where card != nil {
            var turned = context
            turned.translateBy(x: size.width / 2, y: size.height / 2)
            turned.rotate(by: .degrees(360 * Double(index) / Double(cards.count)))
            let place = CGRect(x: -w / 2, y: -size.width * 0.48, width: w, height: h)
            let whole = Path(roundedRect: place, cornerRadius: w * 0.16)
            turned.fill(whole, with: .color(.white))
            turned.fill(Path(roundedRect: place.insetBy(dx: edge, dy: edge), cornerRadius: w * 0.08), with: .color(.logoRed))
            turned.stroke(whole, with: .color(Color(hex: 0x64748B)), lineWidth: w * 0.03)
        }
    }

    /// The cup in the middle, fuller with each king.
    private static func cup(_ context: inout GraphicsContext, _ size: CGSize, _ kings: Int) {
        let w = size.width
        let cup = Path {
            $0.move(to: CGPoint(x: w * 0.18, y: w * 0.1)); $0.addLine(to: CGPoint(x: w * 0.82, y: w * 0.1))
            $0.addLine(to: CGPoint(x: w * 0.7, y: w * 0.92)); $0.addLine(to: CGPoint(x: w * 0.3, y: w * 0.92)); $0.closeSubpath()
        }
        context.fill(cup, with: .color(Color(hex: 0x94A3B8).opacity(0.2)))
        var inside = context
        inside.clip(to: cup)
        inside.fill(Path(CGRect(x: 0, y: w * (0.92 - 0.19 * Double(kings)), width: w, height: w)), with: .color(.navyBright))
        context.stroke(cup, with: .color(Color(hex: 0x64748B)), lineWidth: w * 0.04)
    }
}
