import SwiftUI

private let shaken = Notification.Name("be.industriaapp.shaken")

/// iOS tells the window when someone shakes the phone. SwiftUI has nothing for it.
extension UIWindow {
    open override func motionEnded(_ motion: UIEvent.EventSubtype, with event: UIEvent?) {
        super.motionEnded(motion, with: event)
        if motion == .motionShake { NotificationCenter.default.post(name: shaken, object: nil) }
    }
}

struct MexicoView: View {
    @Environment(AppModel.self) private var model
    /// What the dice show while they roll.
    @State private var tumble: (dice: [Int], angles: [Double])?
    @State private var rolling = false

    /// Changing the names during a game. Before it, the fields are always there.
    @State private var naming = false

    private var game: Mexico { model.mexico }

    private func player(_ index: Int) -> String { playerName(model.partyNames, index) }

    private func roll() { if game.canThrow { rolling = true } }

    private var title: String {
        guard game.finished else { return player(game.turn) }
        return game.losers.count == 1
            ? t("\(player(game.losers[0])) loses this round", "\(player(game.losers[0])) verliest deze ronde", "\(player(game.losers[0])) perd cette manche")
            : t("These players lose this round: ", "Deze spelers verliezen deze ronde: ", "Ces joueurs perdent cette manche : ") + game.losers.map(player).joined(separator: ", ")
    }

    private var result: String {
        if game.finished { return game.scores.values.contains(Mexico.mexico) ? t("Someone threw Mexico, so it counts double.", "Iemand gooide Mexico, dus het telt dubbel.", "Quelqu'un a fait Mexico, donc ça compte double.") : " " }
        return rolling || game.throwsDone == 0 ? " " : Mexico.label(Mexico.score(game.dice))
    }

    private var hint: String {
        if game.finished { return " " }
        if game.canKeep { return t("Tap a die to keep it. Throw \(game.throwsDone) of \(game.limit)", "Tik op een steen om die te laten liggen. Worp \(game.throwsDone) van \(game.limit)", "Touche un dé pour le garder. Lancer \(game.throwsDone) sur \(game.limit)") }
        return game.canThrow ? t("Shake your phone. You may throw \(game.limit) times.", "Schud je gsm. Je mag \(game.limit) keer gooien.", "Secoue ton téléphone. Tu peux lancer \(game.limit) fois.")
            : t("That was your last throw", "Dat was je laatste worp", "C'était ton dernier lancer")
    }

    var body: some View {
        @Bindable var model = model
        ScrollView {
            VStack(spacing: 14) {
                VStack(spacing: 18) {
                    Text(title).font(.title2.bold())
                    HStack(spacing: 28) { ForEach(0..<2, id: \.self, content: die) }
                    Text(result).font(game.finished ? .body.bold() : .largeTitle.bold())
                    Text(hint)
                }
                .multilineTextAlignment(.center).foregroundStyle(.white)
                .padding(.vertical, 24).padding(.horizontal, 12).frame(maxWidth: .infinity)
                .background(Color(hex: 0x14532D), in: RoundedRectangle(cornerRadius: 18))

                HStack(spacing: 10) {
                    if game.finished {
                        action(t("Next round", "Volgende ronde", "Manche suivante"), .navyBright) { model.mexico.newRound() }
                    } else {
                        action(t("Throw", "Gooien", "Lancer"), .logoRed, roll).disabled(!game.canThrow || rolling)
                        action(t("End turn", "Beurt klaar", "Fin du tour"), .navyBright) { model.mexico.next() }.disabled(game.throwsDone == 0 || rolling)
                    }
                }
                scores
                if game == Mexico(lost: game.lost.map { _ in 0 }) {
                    Stepper(t("Number of players: \(game.players)", "Aantal spelers: \(game.players)", "Nombre de joueurs : \(game.players)"),
                            value: Binding(get: { game.players }, set: { model.mexico = Mexico(lost: Array(repeating: 0, count: $0)) }), in: 2...12)
                    NameFields(count: game.players).textFieldStyle(.roundedBorder)
                } else {
                    HStack {
                        Button(t("New game", "Nieuw spel", "Nouvelle partie")) {
                            model.mexico = Mexico(lost: game.lost.map { _ in 0 })
                            naming = false
                        }
                        .disabled(rolling)
                        Spacer()
                        Button(naming ? t("Save names", "Namen bewaren", "Enregistrer les noms") : t("Change names", "Namen wijzigen", "Changer les noms")) { naming.toggle() }
                    }
                    if naming { NameFields(count: game.players).textFieldStyle(.roundedBorder) }
                }
                Text(t(
                    "The highest die counts for ten, so 6 and 4 make 64. Doubles are worth more: 11 is 100 and 66 is 600. 2 and 1 is Mexico and beats everything. Whoever starts decides how often the others may throw. The lowest throw loses. Tied players both lose.",
                    "De hoogste steen telt voor tien, dus 6 en 4 is 64. Dubbels zijn meer waard: 11 is 100 en 66 is 600. 2 en 1 is Mexico en wint van alles. Wie begint, bepaalt hoe vaak de rest mag gooien. De laagste worp verliest. Bij gelijke stand verliezen allebei.",
                    "Le dé le plus haut compte pour dix : 6 et 4 font 64. Les doubles valent plus : 11 vaut 100 et 66 vaut 600. 2 et 1, c'est Mexico, et ça bat tout. Celui qui commence décide combien de fois les autres peuvent lancer. Le plus petit lancer perd. En cas d'égalité, les deux perdent."
                )).foregroundStyle(.secondary)
            }
            .padding(16)
        }
        .background(Color.page)
        .navigationTitle("Mexico").navigationBarTitleDisplayMode(.inline)
        .onReceive(NotificationCenter.default.publisher(for: shaken)) { _ in roll() }
        .task(id: rolling) { await tumbleAndThrow() }
    }

    private func tumbleAndThrow() async {
        guard rolling else { return }
        defer { tumble = nil; rolling = false }
        let tick = UIImpactFeedbackGenerator(style: .light)
        for step in 0..<11 {
            tumble = (dice: (0..<2).map { _ in Int.random(in: 1...6) }, angles: (0..<2).map { _ in Double.random(in: -40...40) })
            tick.impactOccurred()
            // Slower and slower, like real dice.
            guard (try? await Task.sleep(for: .milliseconds(35 + 9 * step))) != nil else { return }
        }
        model.mexico.roll()
        UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
    }

    private func action(_ label: String, _ color: Color, _ run: @escaping () -> Void) -> some View {
        Button(action: run) { Text(label).foregroundStyle(.white).frame(maxWidth: .infinity) }.buttonStyle(.borderedProminent).tint(color).controlSize(.large)
    }

    /// Where the pips are, counted from the top left in rows of three.
    private static let pips = [[4], [0, 8], [0, 4, 8], [0, 2, 6, 8], [0, 2, 4, 6, 8], [0, 2, 3, 5, 6, 8]]

    private func die(_ index: Int) -> some View {
        let kept = game.kept == index, moving = kept ? nil : tumble
        let value = moving?.dice[index] ?? game.dice[index]
        return VStack(spacing: 6) {
            Button { model.mexico.keep(index) } label: {
                Canvas { context, size in
                    for place in Self.pips[value - 1] {
                        let at = CGPoint(x: size.width * (0.25 + 0.25 * Double(place % 3)), y: size.height * (0.25 + 0.25 * Double(place / 3)))
                        context.fill(Path(ellipseIn: CGRect(x: at.x - 10, y: at.y - 10, width: 20, height: 20)), with: .color(kept ? .white : .navy))
                    }
                }
                .frame(width: 112, height: 112).background(kept ? Color.logoRed : .white, in: RoundedRectangle(cornerRadius: 22))
            }
            .buttonStyle(.plain).disabled(!game.canKeep || rolling).rotationEffect(.degrees(moving?.angles[index] ?? 0))
            .accessibilityLabel(kept ? t("Die \(value), kept", "Steen \(value), blijft liggen", "Dé \(value), gardé") : t("Die \(value)", "Steen \(value)", "Dé \(value)"))
            Text(kept ? t("Stays", "Blijft liggen", "Gardé") : " ")
        }
    }

    private var scores: some View {
        Grid(alignment: .leading, verticalSpacing: 8) {
            GridRow {
                Text(t("Player", "Speler", "Joueur"))
                Text(t("This round", "Deze ronde", "Cette manche")).frame(maxWidth: .infinity)
                Text(t("Lost", "Verloren", "Perdu"))
            }
            .font(.subheadline.bold())
            ForEach(0..<game.players, id: \.self) { index in
                GridRow {
                    Text(player(index))
                    Text(game.scores[index].map(Mexico.label) ?? "–").foregroundStyle(game.losers.contains(index) ? Color.logoRed : .primary).frame(maxWidth: .infinity)
                    Text("\(game.lost[index])").gridColumnAlignment(.trailing)
                }
                .fontWeight(index == game.turn && !game.finished ? .bold : .regular)
            }
        }
        .cardStyle()
    }
}
