import Foundation
import SwiftSoup

/// A part of a page on industria.be, in the order of the page.
indirect enum PageBlock: Hashable {
    case heading(String, large: Bool)
    case paragraph(String)
    /// The ratio is width divided by height, when the page says so.
    case picture(URL, String, ratio: Double?)
    case action(String, String)
    /// A card. For a person the picture is a portrait.
    case group([PageBlock], person: Bool)
    /// A question or title that opens to show the rest.
    case foldout(String, [PageBlock])

    func contains(_ words: String) -> Bool {
        switch self {
        case .heading(let text, _), .paragraph(let text), .action(let text, _): return text.localizedCaseInsensitiveContains(words)
        case .picture: return false
        case .group(let blocks, _): return blocks.contains { $0.contains(words) }
        case .foldout(let title, let blocks): return title.localizedCaseInsensitiveContains(words) || blocks.contains { $0.contains(words) }
        }
    }
}

struct IndustriaPage {
    let title: String
    let url: URL
    let blocks: [PageBlock]
}

/// Pages of industria.be, read from the site's public content feed and kept for use offline.
/// The Android app has the same parser in IndustriaPages.kt.
enum IndustriaPages {
    static let site = "https://industria.be"

    static func page(_ slug: String) async throws -> IndustriaPage {
        let file = URL.cachesDirectory.appending(path: "industria-\(slug.filter { $0.isLetter || $0.isNumber || $0 == "-" }).json")
        var address = URLComponents(string: site + "/wp-json/wp/v2/pages")!
        address.queryItems = [URLQueryItem(name: "slug", value: slug), URLQueryItem(name: "_fields", value: "title,link,content")]
        do {
            let json = try await Web.text(address.url!)
            guard let page = try parse(json) else { throw Web.Failure() }
            try? Data(json.utf8).write(to: file, options: .atomic)
            return page
        } catch {
            guard let saved = try? String(contentsOf: file, encoding: .utf8), let page = try parse(saved) else { throw error }
            return page
        }
    }

    /// The name of the page that `url` points to, or nil when it is not a page of industria.be.
    static func slug(_ url: URL) -> String? {
        guard url.scheme == "https", ["industria.be", "www.industria.be"].contains(url.host) else { return nil }
        let path = url.path.split(separator: "/").map(String.init)
        let notPages = ["wp-content", "wp-json", "wp-admin", "activities", "crew", "rewards"]
        guard let first = path.first, let name = path.last, !notPages.contains(first), !notPages.contains(name),
              name.count > 2, !name.contains(".") else { return nil }
        return name
    }

    private struct Answer: Decodable {
        struct Text: Decodable { let rendered: String }
        let title: Text
        let link: URL
        let content: Text
    }

    static func parse(_ json: String) throws -> IndustriaPage? {
        guard let page = try JSONDecoder().decode([Answer].self, from: Data(json.utf8)).first,
              let body = try SwiftSoup.parseBodyFragment(page.content.rendered, site + "/").body() else { return nil }
        try body.select("script, style, svg, iframe, button, .fp-jump, .fp-toc, .industria-activities-carousel, .material-symbols-outlined").remove()
        let title = try body.select("h1").first()?.text() ?? SwiftSoup.parse(page.title.rendered).text()
        try body.select("h1").remove()
        // Links to another place on the same page have no use here.
        try body.select(".wp-block-button a[href^=#]").remove()
        for link in try body.select("a[href]") {
            if try link.attr("href").hasPrefix("#") { try link.removeAttr("href") } else { try link.attr("href", link.absUrl("href")) }
        }
        return IndustriaPage(title: title, url: page.link, blocks: try blocks(body, inCard: false))
    }

    private static let cards: Set = ["fp-card", "fp-step", "fp-vac", "fp-album", "fp-callout", "fp-it-card", "fp-linkcard", "fp-notice"]
    private static let people: Set = ["fp-person", "fp-member"]

    private static func blocks(_ parent: Element, inCard: Bool) throws -> [PageBlock] {
        try parent.children().array().flatMap { try block($0, inCard: inCard) }
    }

    private static func block(_ element: Element, inCard: Bool) throws -> [PageBlock] {
        // SwiftSoup 2.9.6 crashes while listing classNames().
        let classes = Set(try element.attr("class").split(separator: " ").map(String.init))
        let person = !classes.isDisjoint(with: people)
        if person || !classes.isDisjoint(with: cards) {
            let inside = try blocks(element, inCard: true)
            return inside.isEmpty ? [] : [.group(inside, person: person)]
        }
        let text = try element.text()
        switch element.tagName() {
        case "details":
            let title = try element.select("summary").first()
            let name = try title?.text() ?? ""
            try title?.remove()
            return [.foldout(name, try blocks(element, inCard: inCard))]
        case "h2", "h3", "h4", "h5":
            return text.isEmpty ? [] : [.heading(text, large: element.tagName() == "h2")]
        case "img":
            return try picture(element)
        case "p":
            if text.isEmpty { return try element.select("img").array().flatMap(picture) }
            // A small line above a heading, which only repeats it.
            if classes.contains("fp-eyebrow") && !inCard { return [] }
            // The number of a step in a list of steps.
            if classes.contains("fp-num") { return [.heading(t("Step \(text)", "Stap \(text)", "Étape \(text)"), large: false)] }
            if element.children().size() == 1, let link = element.children().first(), link.tagName() == "a", try link.text() == text {
                return try action(link)
            }
            return [.paragraph(try element.html())]
        case "ul", "ol":
            return [.paragraph(try element.outerHtml())]
        case "table":
            return try element.select("tr").array().map { row in
                .paragraph(try row.children().array().map { try $0.html() }.joined(separator: " · "))
            }
        case "a":
            return text.isEmpty ? try blocks(element, inCard: inCard) : try action(element)
        default:
            if element.children().isEmpty() { return text.isEmpty ? [] : [.paragraph(try element.html())] }
            return try blocks(element, inCard: inCard)
        }
    }

    private static func action(_ link: Element) throws -> [PageBlock] {
        let label = try link.text().replacingOccurrences(of: "→", with: "").trimmingCharacters(in: .whitespaces)
        let address = try link.attr("href")
        return address.isEmpty ? [] : [.action(label, address)]
    }

    private static func picture(_ image: Element) throws -> [PageBlock] {
        guard let url = URL(string: try image.absUrl("src")) else { return [] }
        var ratio: Double?
        if let width = Double(try image.attr("width")), let height = Double(try image.attr("height")), height > 0 { ratio = width / height }
        return [.picture(url, try image.attr("alt"), ratio: ratio)]
    }
}
