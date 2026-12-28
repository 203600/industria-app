import Foundation
import SwiftSoup
import SwiftUI

/// Turns the HTML that a teacher wrote in Toledo, or of a page on industria.be, into text with working links. Pictures and
/// embedded files become links.
func teacherText(_ html: String) -> AttributedString {
    var writer = TeacherText()
    if let body = try? SwiftSoup.parseBodyFragment(html, Toledo.site + "/").body() {
        writer.add(body, bold: false, italic: false, link: nil)
    }
    return writer.text
}

/// A paragraph that a teacher wrote in Toledo, or a file or video that stands on its own.
enum TeacherBlock: Equatable {
    case text(AttributedString), heading(AttributedString)
    /// The copyright notice that KU Leuven puts above course material.
    case notice(AttributedString)
    case file(name: String, url: URL, video: Bool)
}

/// Cuts a teacher's text into paragraphs and files. `page` is the text's own page in Toledo.
func teacherBlocks(_ html: String, page: String? = nil) -> [TeacherBlock] {
    guard let body = try? SwiftSoup.parseBodyFragment(html, Toledo.site + "/").body() else { return [] }
    var cutter = BlockCutter(page: page.flatMap { URL(string: $0) })
    cutter.walk(body)
    return cutter.blocks
}

/// Everything that a teacher's text links to, for saving the files.
func teacherLinks(_ html: String) -> [(name: String, url: URL)] {
    let links = (try? SwiftSoup.parseBodyFragment(html, Toledo.site + "/").select("a").array()) ?? []
    return links.compactMap { link in link.address.map { (name: (try? link.text()) ?? "", url: $0) } }
}

private struct BlockCutter {
    let page: URL?
    var blocks: [TeacherBlock] = []

    private static let headings: Set = ["h1", "h2", "h3", "h4", "h5", "h6"]
    private static let lists: Set = ["ul", "ol", "table"]
    private static let containers: Set = ["p", "div", "blockquote", "section", "article"]

    mutating func walk(_ parent: Element) {
        var inline: [Node] = []
        for node in parent.getChildNodes() {
            let element = node as? Element, tag = element?.tagName() ?? ""
            if let element, Self.headings.contains(tag) || Self.lists.contains(tag) {
                add(inline)
                inline = []
                add([element], heading: Self.headings.contains(tag))
            } else if let element, Self.containers.contains(tag) {
                add(inline)
                inline = []
                walk(element)
            } else if tag == "br", !files(in: parent).isEmpty {
                // A file on a line of its own.
                add(inline)
                inline = []
            } else {
                inline.append(node)
            }
        }
        add(inline)
    }

    private mutating func add(_ nodes: [Node], heading: Bool = false) {
        let files = nodes.compactMap { $0 as? Element }.flatMap { self.files(in: $0) }
        let letters = nodes.map(words).joined().filter { !$0.isWhitespace }.count
        let inFiles = files.map { words($0.link) }.joined().filter { !$0.isWhitespace }.count
        if !files.isEmpty && letters == inFiles {
            blocks += files.map { .file(name: $0.name, url: $0.url, video: $0.video) }
            return
        }
        var writer = TeacherText()
        for node in nodes { writer.add(node, bold: false, italic: false, link: nil) }
        let text = writer.text, plain = String(text.characters)
        guard plain.contains(where: { !$0.isWhitespace }) else { return }
        let isNotice = plain.count < 700 && plain.range(of: "auteursrecht|copyright|personal use only", options: [.regularExpression, .caseInsensitive]) != nil
        blocks.append(heading ? .heading(text) : isNotice ? .notice(text) : .text(text))
    }

    private func words(_ node: Node) -> String {
        if let text = node as? TextNode { return text.getWholeText() }
        return (node as? Element).flatMap { try? $0.text() } ?? ""
    }

    private func files(in element: Element) -> [(link: Element, name: String, url: URL, video: Bool)] {
        let links = (try? element.select("a, iframe, [data-bbtype=embedded-app]").array()) ?? []
        return links.compactMap { link in
            // Recordings that play in the app.
            if let player = ["src", "href", "data-bbfile"].lazy.compactMap({ (try? link.attr($0)).flatMap(Gallery.player) }).first, let url = URL(string: player) {
                let names = [link.fileInfo("displayName", "linkName", "title") ?? "", words(link).trimmingCharacters(in: .whitespaces), (try? link.attr("title")) ?? ""]
                return (link, names.first { !$0.isEmpty } ?? Gallery.untitled, url, true)
            }
            // Another video such as a knowledge clip only plays on the page itself, because Toledo has to start its player.
            if let page, (try? link.attr("data-bbtype")) == "embedded-app" {
                let name = link.fileInfo("displayName", "linkName", "title") ?? words(link)
                let label = t("Watch the video", "Video bekijken", "Regarder la vidéo")
                return (link, name.isEmpty ? label : label + ": " + name, page, true)
            }
            guard link.tagName() == "a", (try? link.select("img").isEmpty()) != false, let url = link.address,
                  link.hasAttr("data-bbfile") || url.absoluteString.hasPrefix(Toledo.site + "/bbcswebdav/") else { return nil }
            let name = words(link).trimmingCharacters(in: .whitespaces)
            return (link, name.isEmpty ? link.fileInfo("linkName", "displayName") ?? t("Open file", "Bestand openen", "Ouvrir le fichier") : name, url, false)
        }
    }
}

private extension Element {
    /// The first of `keys` that Toledo filled in about an embedded file.
    func fileInfo(_ keys: String...) -> String? {
        guard let json = try? attr("data-bbfile"), let info = try? JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any] else { return nil }
        return keys.lazy.compactMap { info[$0] as? String }.first { !$0.isEmpty }
    }

    /// Where a link goes. For some files only Toledo's own description says so.
    var address: URL? {
        let href = (try? attr("href")) ?? ""
        if href.isEmpty || href == "#" { return fileInfo("resourceUrl").flatMap { URL(string: $0, relativeTo: URL(string: Toledo.site))?.absoluteURL } }
        return (try? absUrl("href")).flatMap { URL(string: $0) }
    }
}

/// What a teacher wrote in Toledo, with a row for each file or video.
struct TeacherContent: View {
    let html: String
    var page: String?
    @Environment(\.openURL) private var openURL
    @State private var showsNotice = false
    @State private var recording: Video?

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            ForEach(Array(teacherBlocks(html, page: page).enumerated()), id: \.offset) { _, block in
                switch block {
                case .text(let text): Text(text)
                case .heading(let text): Text(text).font(.headline)
                case .notice(let text):
                    VStack(alignment: .leading, spacing: 2) {
                        Text(text).foregroundStyle(.secondary).lineLimit(showsNotice ? nil : 2)
                        if !showsNotice { Button(t("Read more", "Meer lezen", "Lire plus")) { showsNotice = true } }
                    }
                    .font(.footnote)
                case .file(let name, let url, let video):
                    FileRow(name: name, video: video) { if Archive.recording(url) != nil { recording = Video(url: url, name: name) } else { openURL(url) } }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .fullScreenCover(item: $recording) { VideoView(video: $0) }
    }
}

struct FileRow: View {
    let name: String
    var video = false
    let open: () -> Void

    var body: some View {
        Button(action: open) {
            Label(name, systemImage: video ? "play.circle.fill" : name.lowercased().hasSuffix(".pdf") ? "doc.richtext.fill" : "doc.fill")
                .font(.subheadline.weight(.medium)).multilineTextAlignment(.leading)
                .frame(maxWidth: .infinity, alignment: .leading).padding(14)
                .background(Color.accentColor.opacity(0.12), in: RoundedRectangle(cornerRadius: 14))
        }
        .buttonStyle(.plain)
    }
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
        if tag == "a", let address = element.address {
            link = address
            if (try? element.text())?.isEmpty != false, (try? element.select("img").isEmpty()) != false {
                write(element.fileInfo("linkName", "displayName") ?? t("Open file", "Bestand openen", "Ouvrir le fichier"), bold, italic, link)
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
