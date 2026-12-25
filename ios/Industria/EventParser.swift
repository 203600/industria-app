import Foundation
import SwiftSoup

/// Reads activities from the public pages of app.industria.be, which has no API.
/// The Android app has the same parser in EventParser.kt; change both together.
enum EventParser {
    private static let months: [String: Int] = {
        let names = [
            ["januari", "january", "jan"], ["februari", "february", "feb"], ["maart", "march", "mrt", "mar"],
            ["april", "apr"], ["mei", "may"], ["juni", "june", "jun"], ["juli", "july", "jul"],
            ["augustus", "august", "aug"], ["september", "sep"], ["oktober", "october", "okt", "oct"],
            ["november", "nov"], ["december", "dec"],
        ]
        var result: [String: Int] = [:]
        for (index, list) in names.enumerated() { for name in list { result[name] = index + 1 } }
        return result
    }()

    private static let dateLine: NSRegularExpression = {
        let month = months.keys.sorted { $0.count > $1.count }.joined(separator: "|")
        let date = #"(\d{1,2})\s+("# + month + #")\.?\s+(\d{4})"#
        let time = #"(\d{1,2}:\d{2})"#
        let pattern = date + #"(?:,?\s+"# + time + #")?(?:\s*[–—-]\s*(?:"# + date + #"(?:,?\s+"# + time + ")?|" + time + "))?"
        return try! NSRegularExpression(pattern: pattern, options: .caseInsensitive)
    }()

    /// Ids of the activities linked from a month page, in page order.
    static func listIds(_ html: String) throws -> [Int] {
        var ids: [Int] = []
        for link in try SwiftSoup.parse(html).select("a[href]") {
            let path = try link.attr("href").split(separator: "?").first.map(String.init) ?? ""
            guard let match = path.range(of: #"/activities/\d+/?$"#, options: .regularExpression),
                  let id = Int(path[match].filter(\.isNumber)), !ids.contains(id) else { continue }
            ids.append(id)
        }
        return ids
    }

    /// Nil when the page has no title or date that can be read.
    static func detail(id: Int, html: String) throws -> IndustriaEvent? {
        let base = "https://app.industria.be/activities/\(id)/"
        let doc = try SwiftSoup.parse(html, base)
        guard let title = try doc.select("h1").first()?.text(), !title.isEmpty else { return nil }
        let image = try doc.select("img[src*=/files/activities/]").first()?.absUrl("src")

        guard let root = try doc.select("main").first() ?? doc.body() else { return nil }
        // Icons are font ligatures, so their names are page text: "location_on" marks the place.
        var location: String?
        for icon in try root.select("[class*=material-symbols]") where try icon.text() == "location_on" {
            let text = try icon.parent()?.text().replacingOccurrences(of: "location_on", with: "")
                .trimmingCharacters(in: .whitespaces)
            if let text, !text.isEmpty { location = text }
            break
        }
        try root.select("[class*=material-symbols], script, style, nav, header, footer, form, button, a.btn, svg").remove()

        let lines = textLines(root)
        guard let index = lines.firstIndex(where: { firstMatch($0) != nil }),
              let dates = parseDates(lines[index]) else { return nil }
        var rest = Array(lines[(index + 1)...])
        if let location, rest.first == location { rest.removeFirst() }
        return IndustriaEvent(
            id: id, title: title, start: dates.start, end: dates.end, location: location,
            details: rest.joined(separator: "\n"), imageURL: image.flatMap { URL(string: $0) })
    }

    static func parseDates(_ text: String) -> (start: Date, end: Date?)? {
        guard let match = firstMatch(text) else { return nil }
        func group(_ i: Int) -> String? {
            Range(match.range(at: i), in: text).map { String(text[$0]) }
        }
        func date(_ i: Int, _ time: (Int, Int)) -> Date? {
            guard let d = group(i).flatMap({ Int($0) }), let m = group(i + 1).flatMap({ months[$0.lowercased()] }),
                  let y = group(i + 2).flatMap({ Int($0) }) else { return nil }
            return leuvenDate(y, m, d, time.0, time.1)
        }
        func time(_ i: Int) -> (Int, Int)? {
            guard let parts = group(i)?.split(separator: ":").compactMap({ Int($0) }), parts.count == 2,
                  parts[0] < 24, parts[1] < 60 else { return nil }
            return (parts[0], parts[1])
        }

        guard let start = date(1, time(4) ?? (0, 0)) else { return nil }
        var end: Date?
        if group(5) != nil {
            end = date(5, time(8) ?? (23, 59))
        } else if let clock = time(9) {
            end = date(1, clock)
            // "21:30 – 02:00" runs past midnight.
            if let sameDay = end, sameDay <= start { end = leuvenCalendar.date(byAdding: .day, value: 1, to: sameDay) }
        } else if group(4) == nil {
            end = date(1, (23, 59))
        }
        if let value = end, value <= start { end = nil }
        return (start, end)
    }

    private static func firstMatch(_ text: String) -> NSTextCheckingResult? {
        dateLine.firstMatch(in: text, range: NSRange(text.startIndex..., in: text))
    }

    /// Visible text, with one entry per block element or line break.
    private static func textLines(_ root: Element) -> [String] {
        var out = ""
        func walk(_ element: Element) {
            for node in element.getChildNodes() {
                if let text = node as? TextNode {
                    // Line breaks in the HTML source are only spaces on the page.
                    out += text.getWholeText().replacingOccurrences(of: "\n", with: " ")
                } else if let child = node as? Element {
                    if child.tagName() == "br" { out += "\n"; continue }
                    if child.isBlock() { out += "\n" }
                    walk(child)
                    if child.isBlock() { out += "\n" }
                }
            }
        }
        walk(root)
        return out.components(separatedBy: "\n")
            .map { $0.split(whereSeparator: \.isWhitespace).joined(separator: " ") }
            .filter { !$0.isEmpty }
    }
}
