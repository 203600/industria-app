import PDFKit
import SwiftUI

/// The covers of all issues, the newest one large.
struct MagazineView: View {
    let onAbout: () -> Void
    @State private var page: WebPage?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text(t("Industria's student magazine, every two weeks.", "Het studentenblad van Industria, om de twee weken.", "Le magazine étudiant d'Industria, toutes les deux semaines."))
                Loaded(load: { Magazine.issues(try await IndustriaPages.page(t("t-magazine-en", "t-magazine"))) }) { issues in
                    VStack(alignment: .leading, spacing: 16) {
                        if let newest = issues.first {
                            Text(t("Newest issue", "Nieuwste editie", "Dernier numéro")).font(.headline)
                            cover(newest)
                        }
                        LazyVGrid(columns: [GridItem(.flexible(), spacing: 16), GridItem(.flexible())], spacing: 16) {
                            ForEach(issues.dropFirst(), id: \.self) { cover($0) }
                        }
                    }
                }
                HStack {
                    Button("Instagram") { page = WebPage(Magazine.instagram) }
                    Button(t("About the magazine", "Over het magazine", "À propos du magazine"), action: onAbout)
                }
                .buttonStyle(.bordered)
            }
            .padding(20)
        }
        .background(Color.page)
        .navigationTitle("T-magazine").navigationBarTitleDisplayMode(.inline)
        .opens($page)
    }

    private func cover(_ issue: Issue) -> some View {
        NavigationLink {
            ReaderView(issue: issue)
        } label: {
            VStack(alignment: .leading, spacing: 8) {
                Color.card.aspectRatio(0.705, contentMode: .fit)
                    .overlay { AsyncImage(url: issue.cover) { $0.resizable().scaledToFill() } placeholder: { ProgressView() } }
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                Text(issue.title).font(.headline).foregroundStyle(Color.primary)
            }
        }
        .buttonStyle(.plain).accessibilityLabel(issue.title)
    }
}

/// Reads one issue, a page at a time. Pinch or double-tap to zoom.
private struct ReaderView: View {
    let issue: Issue

    var body: some View {
        Loaded(load: { try await Magazine.document(issue.pdf) }) { PDFPages(document: $0).ignoresSafeArea(edges: .horizontal) }
            .frame(maxWidth: .infinity, maxHeight: .infinity).background(Color.page)
            .navigationTitle(issue.title).navigationBarTitleDisplayMode(.inline)
    }
}

private struct PDFPages: UIViewRepresentable {
    let document: PDFDocument

    func makeUIView(context: Context) -> PDFView {
        let view = PDFView()
        view.displayMode = .singlePage
        view.displayDirection = .horizontal
        view.usePageViewController(true)
        view.backgroundColor = .clear
        view.document = document
        view.autoScales = true
        return view
    }

    func updateUIView(_ view: PDFView, context: Context) {}
}
