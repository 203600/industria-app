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
    static func on(_ page: IndustriaPage) -> [PictureCard] { page.cards { $0.hasPrefix(all) && $0 != all } }
}
