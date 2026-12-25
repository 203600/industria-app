import Foundation
import SwiftSoup

/// A card on a page of industria.be that has a picture, a title and a link, such as a photo album.
struct PictureCard: Hashable {
    let title: String
    let picture: URL
    let url: URL
    let text: String?
}

extension IndustriaPage {
    /// The cards with a link that matches, in the order of the page. Albums.kt reads them the same way.
    func cards(_ matches: (String) -> Bool) -> [PictureCard] { blocks.flatMap { cards(in: $0, matches) } }

    private func cards(in block: PageBlock, _ matches: (String) -> Bool) -> [PictureCard] {
        guard case .group(let blocks, _) = block else { return [] }
        var url: URL?, picture: URL?, title: String?, text: String?
        for block in blocks {
            switch block {
            case .action(_, let link) where matches(link): url = url ?? URL(string: link)
            case .picture(let address, _, _): picture = picture ?? address
            case .heading(let words, _): title = title ?? words
            case .paragraph(let html): text = text ?? (try? SwiftSoup.parse(html).text())
            default: break
            }
        }
        if let url, let picture, let title { return [PictureCard(title: title, picture: picture, url: url, text: text)] }
        return blocks.flatMap { cards(in: $0, matches) }
    }
}

enum Albums {
    static let all = "https://media.industria.be/"

    /// The photo albums on the media page of industria.be, the newest first as on the page.
    static func on(_ page: IndustriaPage) -> [PictureCard] { page.cards(isAlbum) }

    static func isAlbum(_ url: String) -> Bool { url.hasPrefix(all) && url != all }
}

struct Photo: Hashable {
    let small: URL
    let large: URL
}

/// Reads a public photo album of Industria the way its web page does, a few photos at a time.
/// Albums.kt does the same.
@MainActor
final class Album {
    struct Info: Equatable {
        let title: String, id: String, key: String
        /// An album can have several sets of photos.
        var sets: [String]
    }

    private let url: URL
    private var info: Info?
    private var page = 1

    init(_ url: URL) { self.url = url }

    var title: String { info?.title ?? "" }

    /// Some more photos, or none after the last one.
    func next() async throws -> [Photo] {
        if info == nil {
            info = Self.parse(try await Web.text(url))
            if info == nil { throw Web.Failure() }
        }
        while let album = info, let set = album.sets.first {
            var address = URLComponents(string: Albums.all + "client/loadphotos/")!
            address.queryItems = ["cuk": album.key, "cid": album.id, "gs": set, "page": "\(page)"].map { URLQueryItem(name: $0, value: $1) }
            var request = URLRequest(url: address.url!, timeoutInterval: 20)
            request.setValue("XMLHttpRequest", forHTTPHeaderField: "X-Requested-With")
            let (photos, last) = try Self.photos(try await URLSession.shared.data(for: request).0)
            if last || photos.isEmpty {
                info?.sets.removeFirst()
                page = 1
            } else {
                page += 1
            }
            if !photos.isEmpty { return photos }
        }
        return []
    }

    nonisolated static func parse(_ html: String) -> Info? {
        func all(_ pattern: String, _ text: String) -> [String] {
            let regex = try! NSRegularExpression(pattern: pattern)
            return regex.matches(in: text, range: NSRange(text.startIndex..., in: text)).compactMap { Range($0.range(at: 1), in: text).map { String(text[$0]) } }
        }
        guard let id = all(#"'collectionId':(\d+)"#, html).first, let key = all(#"'collectionUrlKey':'([^']+)'"#, html).first,
              let sets = all(#"'allGalleries':\[(.*?)\]"#, html).first else { return nil }
        let title = (try? SwiftSoup.parse(html).select("h1").first()?.text()) ?? ""
        return Info(title: title, id: id, key: key, sets: all(#"'slug':'([^']+)'"#, sets))
    }

    /// The photos in one answer of the site, and whether they are the last ones of their set.
    nonisolated static func photos(_ json: Data) throws -> ([Photo], Bool) {
        struct Answer: Decodable { let content: String, isLastPage: Bool? }
        struct Item: Decodable { let pathMedium: String?, pathXxlarge: String? }
        let answer = try JSONDecoder().decode(Answer.self, from: json)
        let photos = try JSONDecoder().decode([Item].self, from: Data(answer.content.utf8)).compactMap { item -> Photo? in
            guard let small = item.pathMedium, let large = item.pathXxlarge, let a = URL(string: "https:" + small), let b = URL(string: "https:" + large) else { return nil }
            return Photo(small: a, large: b)
        }
        return (photos, answer.isLastPage ?? true)
    }
}
