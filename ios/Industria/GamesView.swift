import SwiftUI

enum Game: Hashable { case picker, wiezen, poepen, mexico, bomb, undercover, four, chess, run, ski }

struct GamesView: View {
    @Environment(AppModel.self) private var model
    @Binding var path: [Game]

    var body: some View {
        NavigationStack(path: $path) {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text(t("For Recup, your kot or a break between classes", "Voor in Recup, op kot of tussen de lessen", "Pour Recup, le kot ou entre deux cours")).foregroundStyle(.secondary)
                    NavigationLink(value: Game.ski) {
                        card(skiName, t("Ski or snowboard down the real slopes of Les Sybelles as someone from the praesidium.", "Ski of snowboard van de echte pistes van Les Sybelles als iemand van het praesidium.", "Dévale les vraies pistes des Sybelles à ski ou en snowboard avec quelqu'un du praesidium."), "figure.skiing.downhill", .navyBright)
                    }
                    NavigationLink(value: Game.run) {
                        card(runName, t("Run up the spiral or in the 24-hour run as someone from the praesidium, and dodge everything.", "Ren de spiraal op of in de 24 urenloop als iemand van het praesidium, en ontwijk alles.", "Cours dans la spirale ou aux 24 heures avec quelqu'un du praesidium, et évite tout."), "figure.run", .logoRed)
                    }
                    NavigationLink(value: Game.picker) {
                        card(t("Finger picker", "Vingerkiezer", "Doigt au hasard"), t("Everyone puts a finger on the screen, and the app picks someone, makes teams or decides the order.", "Iedereen legt een vinger op het scherm en de app kiest iemand, maakt teams of bepaalt de volgorde.", "Chacun pose un doigt sur l'écran, et l'appli choisit quelqu'un, forme des équipes ou décide de l'ordre."), "hand.point.up.left.fill", .logoRed)
                    }
                    NavigationLink(value: Game.wiezen) {
                        card(t("Wiezen", "Wiezen", "Whist (wiezen)"), t("Keeps the score of kleurenwiezen or plain wiezen, with your own points.", "Houdt de punten bij van kleurenwiezen of gewoon wiezen, met je eigen puntentelling.", "Compte les points du whist à la couleur ou classique, avec tes propres valeurs."), "suit.spade.fill", .navyBright)
                    }
                    NavigationLink(value: Game.poepen) {
                        card(t("Oh Hell", "Boerenbridge", "L'ascenseur"), t("Say how many tricks you will win. The app keeps the score.", "Zeg hoeveel slagen je gaat halen. De app houdt de punten bij.", "Annonce combien de plis tu vas faire. L'appli compte les points."), "list.number", .logoRed)
                    }
                    NavigationLink(value: Game.mexico) {
                        card("Mexico", t("Shake your phone to throw two dice, and keep one if you like.", "Schud je gsm om twee dobbelstenen te gooien, en laat er een liggen als je wilt.", "Secoue ton téléphone pour lancer deux dés, et garde-en un si tu veux."), "dice.fill", Color(hex: 0x14532D))
                    }
                    NavigationLink(value: Game.bomb) {
                        card(t("Ticking bomb", "Tikkende bom", "Bombe à retardement"), t("Name something from the category and pass the phone on before it goes off.", "Noem iets uit de categorie en geef de gsm door voor de bom ontploft.", "Cite quelque chose de la catégorie et passe le téléphone avant l'explosion."), "timer", Color(hex: 0x18181B))
                    }
                    NavigationLink(value: Game.undercover) {
                        card("Undercover", t("Everyone has the same word, except one. Find out who.", "Iedereen heeft hetzelfde woord, behalve één persoon. Zoek uit wie.", "Tout le monde a le même mot, sauf une personne. Trouve qui."), "theatermasks.fill", Color(hex: 0x6D28D9))
                    }
                    NavigationLink(value: Game.four) {
                        card(t("Four in a row", "Vier op een rij", "Puissance 4"), t("With two on one phone, or against the phone.", "Met twee op één gsm, of tegen de gsm.", "À deux sur un téléphone, ou contre lui."), "circle.grid.3x3.fill", .navyBright)
                    }
                    NavigationLink(value: Game.chess) {
                        card(t("Chess", "Schaken", "Échecs"), t("With two on one phone, or against the phone.", "Met twee op één gsm, of tegen de gsm.", "À deux sur un téléphone, ou contre lui."), "crown.fill", Color(hex: 0x111827))
                    }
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
                case .undercover: UndercoverView()
                case .four: FourView()
                case .chess: ChessView()
                case .run, .ski: FigureGameView(skiing: game == .ski, look: model.ownFigure)
                }
            }
        }
    }

    private func card(_ title: String, _ text: String, _ icon: String, _ color: Color) -> some View {
        HStack(spacing: 16) {
            Image(systemName: icon).font(.largeTitle).frame(width: 44)
            VStack(alignment: .leading, spacing: 4) {
                Text(title).font(.title2.bold())
                Text(text).multilineTextAlignment(.leading)
            }
        }
        .foregroundStyle(.white).padding(20).frame(maxWidth: .infinity, alignment: .leading)
        .background(color, in: RoundedRectangle(cornerRadius: 18))
    }
}
