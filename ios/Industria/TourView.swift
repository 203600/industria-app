import SwiftUI

/// The walkthrough that a new student sees before anything else.
struct TourView: View {
    /// `icon` is nil for Industria's logo.
    private struct TourPage {
        let icon: String?
        let color: Color
        let title: String
        let text: String
    }

    /// The page about Toledo, which offers to log in.
    private static let toledoPage = 1

    @Environment(AppModel.self) private var model
    let done: () -> Void
    @State private var index = 0
    @State private var page: WebPage?

    private var pages: [TourPage] {
        [
            TourPage(icon: nil, color: .navyBright, title: t("Welcome to Industria", "Welkom bij Industria", "Bienvenue chez Industria"),
                     text: t("Your studies and Industria in one app. This short tour shows where everything is.",
                             "Je studie en Industria in één app. Deze korte rondleiding toont waar alles staat.",
                             "Tes études et Industria dans une seule appli. Cette courte visite te montre où tout se trouve.")),
            TourPage(icon: "graduationcap.fill", color: .navyBright, title: t("Toledo", "Toledo", "Toledo"),
                     text: t("Your courses, files, grades and deadlines, plus Alma, the libraries and printing. You log in on KU Leuven's own page, so the app doesn't store your password.",
                             "Je vakken, bestanden, punten en deadlines, en ook Alma, de bibliotheken en printen. Je logt in op de pagina van KU Leuven zelf, dus de app bewaart je wachtwoord niet.",
                             "Tes cours, fichiers, notes et échéances, et aussi Alma, les bibliothèques et l'impression. Tu te connectes sur la page de la KU Leuven, donc l'appli n'enregistre pas ton mot de passe.")),
            TourPage(icon: "calendar", color: Color(hex: 0x15803D), title: t("Agenda", "Agenda", "Agenda"),
                     text: t("Your classes, exams, deadlines and shifts together. Tap Add for your own plans.",
                             "Je lessen, examens, deadlines en shiften samen. Tik op Toevoegen voor je eigen plannen.",
                             "Tes cours, examens, échéances et shifts réunis. Touche Ajouter pour tes propres projets.")),
            TourPage(icon: "party.popper.fill", color: .logoRed, title: t("Events and Industria", "Events en Industria", "Events et Industria"),
                     text: t("Find activities and sign up. In the Industria tab you'll also find Recup, the T-magazine, the songbook and your crew points.",
                             "Vind activiteiten en schrijf je in. In de tab Industria vind je ook Recup, het T-magazine, het liederboek en je crewpunten.",
                             "Trouve des activités et inscris-toi. Dans l'onglet Industria, tu trouveras aussi Recup, le T-magazine, le chansonnier et tes points crew.")),
            TourPage(icon: "dice.fill", color: Color(hex: 0x7E22CE), title: t("Games", "Spelletjes", "Jeux"),
                     text: t("For Recup or your kot: a finger picker, Mexico, Undercover, a ticking bomb and score counters for card games. Open them from Home.",
                             "Voor in Recup of op kot: een vingerkiezer, Mexico, Undercover, een tikkende bom en scoretellers voor kaartspelen. Je opent ze op Home.",
                             "Pour Recup ou ton kot : un choix au doigt, Mexico, Undercover, une bombe et des compteurs de points pour les jeux de cartes. Ouvre-les depuis Home.")),
            TourPage(icon: "gearshape.fill", color: .navyBright, title: t("Make it yours", "Maak het van jou", "À ta façon"),
                     text: t("Tap the gear on Home for reminders and what Home shows. You can open this tour again there too.",
                             "Tik op het tandwiel op Home voor herinneringen en wat Home toont. Daar kun je ook deze rondleiding opnieuw openen.",
                             "Touche l'engrenage sur Home pour les rappels et le contenu de Home. Tu peux aussi y revoir cette visite.")),
        ]
    }

    var body: some View {
        let pages = pages
        VStack(spacing: 16) {
            Button(t("Skip", "Overslaan", "Passer"), action: done).frame(maxWidth: .infinity, alignment: .trailing)
            TabView(selection: $index) {
                ForEach(pages.indices, id: \.self) { number in
                    ScrollView {
                        VStack(spacing: 20) {
                            picture(pages[number])
                            Text(pages[number].title).font(.title.bold())
                            Text(pages[number].text).foregroundStyle(.secondary)
                            if number == 0 { LanguagePicker() }
                            if number == Self.toledoPage {
                                if model.toledo.userId != nil {
                                    Text(t("You're logged in.", "Je bent ingelogd.", "Tu es connecté.")).foregroundStyle(Color.accentColor)
                                } else {
                                    Button(t("Log in with KU Leuven", "Inloggen met KU Leuven", "Se connecter avec KU Leuven")) { page = WebPage(Toledo.login) }.buttonStyle(.bordered)
                                }
                            }
                        }
                        .multilineTextAlignment(.center).padding(.top, 60).padding(.bottom, 50).padding(.horizontal, 12)
                    }
                    .tag(number)
                }
            }
            .tabViewStyle(.page).indexViewStyle(.page(backgroundDisplayMode: .always))
            Button {
                if index == pages.count - 1 { done() } else { withAnimation { index += 1 } }
            } label: {
                Text(index == pages.count - 1 ? t("Get started", "Aan de slag", "C'est parti") : t("Next", "Volgende", "Suivant")).frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent).controlSize(.large)
        }
        .padding(20)
        .background(Color.page)
        .opens($page)
    }

    @ViewBuilder private func picture(_ page: TourPage) -> some View {
        if let icon = page.icon {
            Image(systemName: icon).font(.system(size: 58)).foregroundStyle(.white).frame(width: 140, height: 140).background(page.color, in: Circle()).accessibilityHidden(true)
        } else {
            Image("Mark").resizable().scaledToFit().padding(14).frame(width: 140, height: 140).background(.white, in: Circle()).accessibilityHidden(true)
        }
    }
}

struct LanguagePicker: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        Picker(t("Language", "Taal", "Langue"), selection: Binding(
            get: { model.settings.language ?? "" }, set: { model.settings.language = $0.isEmpty ? nil : $0 })) {
            Text(t("Phone", "Telefoon", "Téléphone")).tag("")
            Text("English").tag("en")
            Text("Nederlands").tag("nl")
            Text("Français").tag("fr")
        }
        .pickerStyle(.segmented)
    }
}
