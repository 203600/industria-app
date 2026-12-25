import PDFKit
import SwiftUI

/// One issue of Industria's T-magazine.
struct Issue: Hashable {
    let title: String
    let cover: URL
    let pdf: URL
}

/// Magazine.kt reads the issues the same way.
enum Magazine {
    static let instagram = "https://www.instagram.com/tmagindustria/"

    /// The issues on the T-magazine page of industria.be, the newest first as on the page.
    static func issues(_ page: IndustriaPage) -> [Issue] { page.blocks.flatMap { issues(in: $0) } }

    private static func issues(in block: PageBlock) -> [Issue] {
        guard case .group(let blocks, _) = block else { return [] }
        var pdf: URL?, cover: URL?, title: String?
        for block in blocks {
            switch block {
            case .action(_, let link) where link.hasSuffix(".pdf"): pdf = pdf ?? URL(string: link)
            case .picture(let url, _, _): cover = cover ?? url
            case .heading(let text, _): title = title ?? text
            default: break
            }
        }
        if let pdf, let cover, let title { return [Issue(title: title, cover: cover, pdf: pdf)] }
        return blocks.flatMap { issues(in: $0) }
    }

    /// Downloads an issue once, so that it also opens without a connection later.
    static func document(_ pdf: URL) async throws -> PDFDocument {
        let file = URL.cachesDirectory.appending(path: pdf.lastPathComponent)
        if let saved = PDFDocument(url: file) { return saved }
        let (data, response) = try await URLSession.shared.data(from: pdf)
        guard (response as? HTTPURLResponse)?.statusCode == 200, let document = PDFDocument(data: data) else { throw Web.Failure() }
        try? data.write(to: file, options: .atomic)
        return document
    }
}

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
