import Foundation
import SwiftSoup

/// Turns the HTML that a teacher wrote in Toledo, or of a page on industria.be, into text with working links. Pictures and
/// embedded files become links.
func teacherText(_ html: String) -> AttributedString {
    var writer = TeacherText()
    if let body = try? SwiftSoup.parseBodyFragment(html, Toledo.site + "/").body() {
        writer.add(body, bold: false, italic: false, link: nil)
    }
    return writer.text
}

private struct TeacherText {
    var text = AttributedString()
    /// Line breaks to write before the next words, so none are left at the start or the end.
    private var breaks = 0
    private var spaced = true

    private static let blocks: Set = ["p", "div", "ul", "ol", "table", "blockquote", "h1", "h2", "h3", "h4", "h5", "h6"]

    mutating func add(_ node: Node, bold: Bool, italic: Bool, link: URL?) {
        if let words = node as? TextNode {
            write(words.getWholeText(), bold, italic, link)
            return
        }
        guard let element = node as? Element else { return }
        let tag = element.tagName()
        switch tag {
        case "script", "style": return
        case "br":
            breaks += 1
            return
        case "img":
            let label = (try? element.attr("alt")) ?? ""
            write(label.isEmpty ? t("Picture", "Afbeelding", "Image") : t("Picture: \(label)", "Afbeelding: \(label)", "Image : \(label)"), bold, italic,
                  link ?? (try? element.absUrl("src")).flatMap { URL(string: $0) })
            return
        default: break
        }
        var link = link
        if tag == "a", let address = (try? element.absUrl("href")).flatMap({ URL(string: $0) }) {
            link = address
            if (try? element.text())?.isEmpty != false, (try? element.select("img").isEmpty()) != false {
                let file = (try? element.attr("data-bbfile"))
                    .flatMap { try? JSONSerialization.jsonObject(with: Data($0.utf8)) as? [String: Any] }
                write(file?["linkName"] as? String ?? t("Open file", "Bestand openen", "Ouvrir le fichier"), bold, italic, link)
                return
            }
        }
        let block = Self.blocks.contains(tag)
        if block { breaks = max(breaks, 2) }
        if tag == "li" || tag == "tr" { breaks = max(breaks, 1) }
        if tag == "li" { write("• ", bold, italic, nil) }
        let strong = bold || ["b", "strong", "th"].contains(tag) || (tag.count == 2 && tag.hasPrefix("h") && tag != "hr")
        for child in element.getChildNodes() {
            add(child, bold: strong, italic: italic || tag == "i" || tag == "em", link: link)
        }
        if tag == "td" || tag == "th" { write(" ", false, false, nil) }
        if block { breaks = max(breaks, 2) }
    }

    private mutating func write(_ words: String, _ bold: Bool, _ italic: Bool, _ link: URL?) {
        var words = words.replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression)
        if spaced || breaks > 0, words.hasPrefix(" ") { words.removeFirst() }
        guard !words.isEmpty else { return }
        if breaks > 0 && !text.characters.isEmpty { text += AttributedString(String(repeating: "\n", count: min(breaks, 2))) }
        breaks = 0
        spaced = words.hasSuffix(" ")
        var piece = AttributedString(words)
        var style: InlinePresentationIntent = []
        if bold { style.insert(.stronglyEmphasized) }
        if italic { style.insert(.emphasized) }
        if !style.isEmpty { piece.inlinePresentationIntent = style }
        if let link, ["https", "http", "mailto", "tel"].contains(link.scheme) { piece.link = link }
        text += piece
    }
}
