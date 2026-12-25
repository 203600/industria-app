import SwiftUI

/// Printing at KU Leuven. The text is from KU Leuven's "Web printing met PaperCut", August 2026.
/// PrintScreen.kt has the same text.
struct PrintView: View {
    @State private var page: WebPage?

    private var steps: [String] { [
        t("Connect to KU Leuven's Wi-Fi, Campusroam or eduroam. Printing only works on their network.", "Verbind met de wifi van KU Leuven, Campusroam of eduroam. Printen werkt alleen op hun netwerk."),
        t("Tap Print a document and log in with your student number.", "Tik op Document printen en log in met je studentennummer."),
        t("Tap Submit a Job (Opdracht aanbieden) under Web Print.", "Tik onder Web Print op Opdracht aanbieden (Submit a Job)."),
        t("Choose KULeuvenBlack or KULeuvenColor, single or double-sided, and the number of copies.", "Kies KULeuvenBlack of KULeuvenColor, enkel- of dubbelzijdig, en het aantal kopieën."),
        t("Upload your file from this phone and wait until the job is held in the queue.", "Laad je bestand op van deze telefoon en wacht tot de opdracht in de wachtrij staat."),
        t("Go to a Ricoh printer with a Print Anywhere sticker and hold your student card to it.", "Ga naar een Ricoh-printer met een sticker Print Anywhere en hou je studentenkaart ertegen."),
    ] }

    var body: some View {
        Page(title: t("Print", "Printen"), subtitle: t("Send a document to a KU Leuven printer", "Stuur een document naar een printer van KU Leuven")) {
            Button { page = WebPage(Links.print) } label: {
                Label(t("Print a document", "Document printen"), systemImage: "printer.fill").frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent).controlSize(.large)
            SectionTitle(t("How it works", "Hoe het werkt"))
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
            SectionTitle(t("Good to know", "Goed om te weten"))
            VStack(alignment: .leading, spacing: 8) {
                Text(t("Files", "Bestanden")).font(.headline)
                Text(t("PDF, Word and RTF work. Photos, Excel and PowerPoint don't, so save those as a PDF first.", "PDF, Word en RTF werken. Foto's, Excel en PowerPoint niet, dus sla die eerst op als PDF."))
                Text(t("Price", "Prijs")).font(.headline)
                Text(t("KULeuvenBlack costs €0.05 per page. The printer shows the price of colour pages before you print.", "KULeuvenBlack kost €0,05 per pagina. De printer toont de prijs van kleurenpagina's voor je print."))
                Text(t("Credit", "Krediet")).font(.headline)
                Text(t("Check your balance under Summary, and add €2, €5, €10 or €25 under Print Credit Top-Up. Both are in the menu after you log in.", "Bekijk je saldo bij Overzicht en voeg €2, €5, €10 of €25 toe bij Print Credit Top-Up. Beide staan in het menu nadat je bent ingelogd."))
            }
            .cardStyle()
            Button(t("KU Leuven's printing help", "Printhulp van KU Leuven")) { page = WebPage(Links.printHelp) }
        }
        .opens($page)
    }
}
