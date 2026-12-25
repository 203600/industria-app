import SwiftUI

/// The games open over the whole screen, because an iPhone's bottom bar has room for only five tabs.
struct GamesView: View {
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text(t("For Recup, your kot or a break between classes", "Voor in Recup, op kot of tussen de lessen", "Pour Recup, le kot ou entre deux cours")).foregroundStyle(.secondary)
                    NavigationLink { PickerView() } label: {
                        card(t("Finger picker", "Vingerkiezer", "Doigt au hasard"), t("Everyone puts a finger on the screen, and the app picks someone, makes teams or decides the order.", "Iedereen legt een vinger op het scherm en de app kiest iemand, maakt teams of bepaalt de volgorde.", "Chacun pose un doigt sur l'écran, et l'appli choisit quelqu'un, forme des équipes ou décide de l'ordre."), "hand.point.up.left.fill", .logoRed)
                    }
                    NavigationLink { WiezenView() } label: {
                        card(t("Wiezen", "Wiezen", "Whist (wiezen)"), t("Keeps the score of kleurenwiezen or plain wiezen, with your own points.", "Houdt de punten bij van kleurenwiezen of gewoon wiezen, met je eigen puntentelling.", "Compte les points du whist à la couleur ou classique, avec tes propres valeurs."), "suit.spade.fill", .navyBright)
                    }
                }
                .buttonStyle(.plain).padding(20)
            }
            .background(Color.page)
            .navigationTitle(t("Games", "Spelletjes", "Jeux"))
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(t("Done", "Klaar", "OK")) { dismiss() } } }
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
