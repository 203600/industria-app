import SwiftUI

/// Printing at KU Leuven. The text is from KU Leuven's "Web printing met PaperCut", August 2026.
/// PrintScreen.kt has the same text.
struct PrintView: View {
    @Environment(AppModel.self) private var model
    @State private var page: WebPage?

    private var steps: [String] { [
        t("Connect to KU Leuven's Wi-Fi, Campusroam or eduroam. Printing only works on their network.", "Verbind met de wifi van KU Leuven, Campusroam of eduroam. Printen werkt alleen op hun netwerk.", "Connecte-toi au Wi-Fi de KU Leuven, Campusroam ou eduroam. L'impression ne marche que sur leur réseau."),
        t("Tap Print a document and log in with your student number.", "Tik op Document printen en log in met je studentennummer.", "Touche Imprimer un document et connecte-toi avec ton numéro d'étudiant."),
        t("Tap Submit a Job (Opdracht aanbieden) under Web Print.", "Tik onder Web Print op Opdracht aanbieden (Submit a Job).", "Touche Submit a Job (Opdracht aanbieden) sous Web Print."),
        t("Choose KULeuvenBlack or KULeuvenColor, single or double-sided, and the number of copies.", "Kies KULeuvenBlack of KULeuvenColor, enkel- of dubbelzijdig, en het aantal kopieën.", "Choisis KULeuvenBlack ou KULeuvenColor, recto ou recto verso, et le nombre de copies."),
        t("Upload your file from this phone and wait until the job is held in the queue.", "Laad je bestand op van deze telefoon en wacht tot de opdracht in de wachtrij staat.", "Envoie ton fichier depuis ce téléphone et attends que l'impression soit en file d'attente."),
        t("Go to a Ricoh printer with a Print Anywhere sticker and hold your student card to it.", "Ga naar een Ricoh-printer met een sticker Print Anywhere en hou je studentenkaart ertegen.", "Va à une imprimante Ricoh avec un autocollant Print Anywhere et présente ta carte d'étudiant."),
    ] }

    var body: some View {
        Page(title: t("Print", "Printen", "Imprimer"), subtitle: t("Send a document to a KU Leuven printer", "Stuur een document naar een printer van KU Leuven", "Envoie un document à une imprimante de KU Leuven")) {
            Button { page = WebPage(Links.print) } label: {
                Label(t("Print a document", "Document printen", "Imprimer un document"), systemImage: "printer.fill").frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent).controlSize(.large)
            VStack(alignment: .leading, spacing: 8) {
                Text(t("Print credit", "Printkrediet", "Crédit d'impression")).font(.headline)
                if let credit = model.printCredit {
                    Text(credit.amount).font(.title.bold())
                    let day = credit.at.relative(to: model.today)
                    Text(t("Last checked: \(day), \(credit.at.clock)", "Laatst bekeken: \(day), \(credit.at.clock)", "Dernière vérification : \(day), \(credit.at.clock)")).foregroundStyle(.secondary)
                    Text(t("To update it, tap Print a document on KU Leuven's Wi-Fi.", "Tik op Document printen op de wifi van KU Leuven om het bij te werken.", "Pour l'actualiser, touche Imprimer un document sur le Wi-Fi de KU Leuven."))
                } else {
                    Text(t("Your credit shows up here once you've logged in through Print a document.", "Je krediet verschijnt hier zodra je bent ingelogd via Document printen.", "Ton crédit apparaît ici une fois que tu t'es connecté via Imprimer un document."))
                }
            }
            .cardStyle()
            SectionTitle(t("How it works", "Hoe het werkt", "Comment ça marche"))
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(steps.enumerated()), id: \.offset) { index, step in
                    HStack(alignment: .firstTextBaseline, spacing: 12) {
                        Text("\(index + 1)").font(.subheadline.bold()).foregroundStyle(.white)
                            .frame(width: 28, height: 28).background(Color.logoRed, in: Circle())
                        Text(step)
                    }
                    .accessibilityElement(children: .combine)
                }
            }
            .cardStyle()
            SectionTitle(t("Good to know", "Goed om te weten", "Bon à savoir"))
            VStack(alignment: .leading, spacing: 8) {
                Text(t("Files", "Bestanden", "Fichiers")).font(.headline)
                Text(t("PDF, Word and RTF work. Photos, Excel and PowerPoint don't, so save those as a PDF first.", "PDF, Word en RTF werken. Foto's, Excel en PowerPoint niet, dus sla die eerst op als PDF.", "PDF, Word et RTF fonctionnent. Pas les photos, Excel ni PowerPoint : enregistre-les d'abord en PDF."))
                Text(t("Price", "Prijs", "Prix")).font(.headline)
                Text(t("KULeuvenBlack costs €0.05 per page. The printer shows the price of colour pages before you print.", "KULeuvenBlack kost €0,05 per pagina. De printer toont de prijs van kleurenpagina's voor je print.", "KULeuvenBlack coûte 0,05 € par page. L'imprimante affiche le prix des pages en couleur avant d'imprimer."))
                Text(t("Credit", "Krediet", "Crédit")).font(.headline)
                Text(t("Check your balance under Summary, and add €2, €5, €10 or €25 under Print Credit Top-Up. Both are in the menu after you log in.", "Bekijk je saldo bij Overzicht en voeg €2, €5, €10 of €25 toe bij Print Credit Top-Up. Beide staan in het menu nadat je bent ingelogd.", "Vérifie ton solde sous Summary et ajoute 2, 5, 10 ou 25 € sous Print Credit Top-Up. Les deux sont dans le menu une fois connecté."))
            }
            .cardStyle()
            Button(t("KU Leuven's printing help", "Printhulp van KU Leuven", "Aide à l'impression de KU Leuven")) { page = WebPage(Links.printHelp) }
        }
        .opens($page)
    }
}
