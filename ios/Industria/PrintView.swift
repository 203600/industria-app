import SwiftUI

/// Printing at KU Leuven. The text is from KU Leuven's "Web printing met PaperCut", August 2026.
/// PrintScreen.kt has the same text.
struct PrintView: View {
    @State private var page: WebPage?

    private let steps = [
        "Connect to KU Leuven's Wi-Fi, Campusroam or eduroam. Printing only works on their network.",
        "Tap Print a document and log in with your student number.",
        "Tap Submit a Job (Opdracht aanbieden) under Web Print.",
        "Choose KULeuvenBlack or KULeuvenColor, single or double-sided, and the number of copies.",
        "Upload your file from this phone and wait until the job is held in the queue.",
        "Go to a Ricoh printer with a Print Anywhere sticker and hold your student card to it.",
    ]

    var body: some View {
        Page(title: "Print", subtitle: "Send a document to a KU Leuven printer") {
            Button { page = WebPage(Links.print) } label: {
                Label("Print a document", systemImage: "printer.fill").frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent).controlSize(.large)
            SectionTitle("How it works")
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
            SectionTitle("Good to know")
            VStack(alignment: .leading, spacing: 8) {
                Text("Files").font(.headline)
                Text("PDF, Word and RTF work. Photos, Excel and PowerPoint don't, so save those as a PDF first.")
                Text("Price").font(.headline)
                Text("KULeuvenBlack costs €0.05 per page. The printer shows the price of colour pages before you print.")
                Text("Credit").font(.headline)
                Text("Check your balance under Summary, and add €2, €5, €10 or €25 under Print Credit Top-Up. Both are in the menu after you log in.")
            }
            .cardStyle()
            Button("KU Leuven's printing help") { page = WebPage(Links.printHelp) }
        }
        .opens($page)
    }
}
