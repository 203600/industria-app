import PDFKit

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
    static func issues(_ page: IndustriaPage) -> [Issue] {
        page.cards { $0.hasSuffix(".pdf") }.map { Issue(title: $0.title, cover: $0.picture, pdf: $0.url) }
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
