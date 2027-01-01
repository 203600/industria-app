import SwiftUI

let pimpampetName = "Pimpampet", circleName = "Circle of Death"

enum Game: Hashable { case picker, wiezen, poepen, mexico, bomb, undercover, pimpampet, circle, four, chess, run, ski }

struct GamesView: View {
    @Environment(AppModel.self) private var model
    @Binding var path: [Game]

    var body: some View {
        NavigationStack(path: $path) {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(t("For Recup, your kot or a break between classes", "Voor in Recup, op kot of tussen de lessen", "Pour Recup, le kot ou entre deux cours")).foregroundStyle(.secondary)
                    // One colour for each kind of game.
                    group(t("With the praesidium and Recup", "Met het praesidium en Recup", "Avec le praesidium et Recup"), .logoRed, [
                        (.ski, skiName, "figure.skiing.downhill"),
                        (.run, runName, "figure.run"),
                    ])
                    group(t("With a group", "Met een groep", "En groupe"), .navyBright, [
                        (.picker, t("Finger picker", "Vingerkiezer", "Doigt au hasard"), "hand.point.up.left.fill"),
                        (.undercover, "Undercover", "theatermasks.fill"),
                        (.mexico, "Mexico", "dice.fill"),
                        (.bomb, t("Ticking bomb", "Tikkende bom", "Bombe à retardement"), "timer"),
                        (.pimpampet, pimpampetName, "textformat.abc"),
                        (.circle, circleName, "wineglass.fill"),
                    ])
                    group(t("Keep the score of a card game", "Punten tellen bij het kaarten", "Compter les points aux cartes"), Color(hex: 0x15803D), [
                        (.wiezen, t("Wiezen", "Wiezen", "Whist (wiezen)"), "suit.spade.fill"),
                        (.poepen, t("Oh Hell", "Boerenbridge", "L'ascenseur"), "list.number"),
                    ])
                    group(t("For two, or against the phone", "Met twee, of tegen de gsm", "À deux, ou contre le téléphone"), Color(hex: 0x475569), [
                        (.four, t("Four in a row", "Vier op een rij", "Puissance 4"), "circle.grid.3x3.fill"),
                        (.chess, t("Chess", "Schaken", "Échecs"), "crown.fill"),
                    ])
                }
                .buttonStyle(.plain).padding(20)
            }
            .background(Color.page)
            .navigationTitle(t("Games", "Spelletjes", "Jeux"))
            .navigationDestination(for: Game.self) { game in
                switch game {
                case .picker: PickerView()
                case .wiezen: WiezenView()
                case .poepen: PoepenView()
                case .mexico: MexicoView()
                case .bomb: BombView()
                case .pimpampet: PimpampetView()
                case .circle: CircleView()
                case .undercover: UndercoverView()
                case .four: FourView()
                case .chess: ChessView()
                case .run, .ski: FigureGameView(skiing: game == .ski, look: model.ownFigure)
                }
            }
        }
    }

    /// Games as small apps, four next to each other, with the name below, like on the home screen of a phone.
    private func group(_ title: String, _ color: Color, _ games: [(game: Game, name: String, icon: String)]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title).font(.headline).accessibilityAddTraits(.isHeader)
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 0, alignment: .top), count: 4), spacing: 14) {
                ForEach(games, id: \.game) { app in
                    NavigationLink(value: app.game) {
                        VStack(spacing: 6) {
                            Image(systemName: app.icon).font(.system(size: 30)).foregroundStyle(.white).frame(width: 64, height: 64)
                                .background(color.gradient, in: RoundedRectangle(cornerRadius: 15, style: .continuous))
                            Text(app.name).font(.caption.weight(.medium)).multilineTextAlignment(.center)
                        }
                        .frame(maxWidth: .infinity).contentShape(Rectangle())
                    }
                }
            }
        }
        .padding(.top, 10)
    }
}
