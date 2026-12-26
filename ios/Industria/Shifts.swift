import Foundation
import SwiftSoup

/// A shift at an Industria activity that the student signed up for.
struct Shift: Codable, Equatable, Identifiable {
    let title: String
    let start: Date
    let end: Date?
    let location: String?

    var id: String { "shift|\(title)|\(start.timeIntervalSince1970)|\(location ?? "")" }
}

/// What app.industria.be/shifts/me/ says. `points` is nil when the page doesn't show them.
struct MyShifts: Codable, Equatable {
    var points: Int?
    var shifts: [Shift]
}

/// Reads "My shifts" on app.industria.be. The Android app has the same parser in Shifts.kt; change both together.
/// A shift needs a date and a time on the page. Anything else is left out instead of guessed.
enum ShiftParser {
    private static func capture(_ pattern: String, _ text: String) -> String? {
        let regex = try! NSRegularExpression(pattern: pattern, options: .caseInsensitive)
        guard let match = regex.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)),
              let range = Range(match.range(at: 1), in: text) else { return nil }
        return String(text[range])
    }

    private static func startsWithTime(_ line: String) -> Bool { capture(#"^(\d{1,2}:\d{2})"#, line) != nil }

    /// Activities that the page lets the student pick, because it only shows the shifts of picked ones.
    static func activityIds(_ html: String) throws -> [Int] {
        let doc = try SwiftSoup.parse(html)
        let links = try doc.select("main a[href*=a=]").compactMap { capture(#"[?&]a=(\d+)"#, try $0.attr("href")) }
        let fields = try doc.select("main input[name=a], main select[name=a] option").map { try $0.attr("value") }
        var ids: [Int] = []
        for id in (links + fields).compactMap({ Int($0) }) where !ids.contains(id) { ids.append(id) }
        return ids
    }

    static func parse(_ html: String) throws -> MyShifts {
        let doc = try SwiftSoup.parse(html)
        guard let main = try doc.select("main").first() ?? doc.body() else { return MyShifts(points: nil, shifts: []) }
        let points = capture(#"(?:mijn punten|my points)\D{0,20}(\d+)"#, try main.text()).flatMap { Int($0) }
        // The site shows each shift as a card on small screens, next to a timeline for large ones.
        let cards = try main.select("article.shifts-mobile-card").array()
        if !cards.isEmpty {
            var shifts: [Shift] = []
            for card in cards {
                if let shift = try self.card(card), !shifts.contains(shift) { shifts.append(shift) }
            }
            return MyShifts(points: points, shifts: shifts)
        }
        // The list to pick activities from has dates too, but those are not shifts.
        try main.select("label:has(input), select, a[href*=a=]").remove()
        var shifts: [Shift] = []
        for element in try main.getAllElements() where hasDate(element) && !element.children().contains(where: hasDate) {
            if let shift = try shift(element), !shifts.contains(shift) { shifts.append(shift) }
        }
        return MyShifts(points: points, shifts: shifts)
    }

    /// "09/02/2027 10:00 – 11:00". A second date for a shift past midnight is a guess.
    private static let cardTime = try! NSRegularExpression(
        pattern: #"(\d{2})/(\d{2})/(\d{4})\D{1,3}(\d{1,2}):(\d{2})\s*[–-]\s*(?:(\d{2})/(\d{2})/(\d{4})\D{1,3})?(\d{1,2}):(\d{2})"#)

    static func hasCardTime(_ text: String) -> Bool {
        cardTime.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)) != nil
    }

    static func card(_ card: Element) throws -> Shift? {
        let text = try card.text()
        guard let match = cardTime.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)) else { return nil }
        func number(_ i: Int) -> Int? { Range(match.range(at: i), in: text).flatMap { Int(text[$0]) } }
        guard let day = number(1), let month = number(2), let year = number(3),
              let hour = number(4), let minute = number(5), let endHour = number(9), let endMinute = number(10),
              let start = leuvenDate(year, month, day, hour, minute),
              var end = leuvenDate(number(8) ?? year, number(7) ?? month, number(6) ?? day, endHour, endMinute) else { return nil }
        if end <= start { end = leuvenCalendar.date(byAdding: .day, value: 1, to: end) ?? end }
        // The role, such as "Opbouw", says little without the activity above it.
        let role = try card.select("h1, h2, h3, h4").first()?.text() ?? ""
        let activity = try card.select(".card-body > div.small").first()?.text() ?? ""
        let title = [role, activity].filter { !$0.isEmpty }.joined(separator: ", ")
        return Shift(title: title.isEmpty ? t("Industria shift", "Industria-shift", "Shift Industria") : title, start: start, end: end, location: nil)
    }

    private static func hasDate(_ element: Element) -> Bool {
        ((try? element.text()).flatMap { EventParser.parseDates($0) }) != nil
    }

    private static func shift(_ date: Element) throws -> Shift? {
        // The largest part of the page around this date that has no other date and not the page title.
        var box = date
        while let parent = box.parent() {
            if try parent.tagName() == "main" || parent.select("h1").first() != nil { break }
            if parent.children().filter({ hasDate($0) }).count > 1 { break }
            box = parent
        }
        var location: String?
        for icon in try box.select("[class*=material-symbols]") where try icon.text() == "location_on" {
            let text = try icon.parent()?.text().replacingOccurrences(of: "location_on", with: "")
                .trimmingCharacters(in: .whitespaces)
            if let text, !text.isEmpty { location = text }
            break
        }
        var title = try box.select("h2, h3, h4, h5, h6, strong, b").first()?.text() ?? ""
        if EventParser.parseDates(title) != nil { title = "" }
        try box.select("[class*=material-symbols], script, style, button, a.btn, svg, input").remove()
        let lines = EventParser.textLines(box)
        guard let index = lines.firstIndex(where: { EventParser.parseDates($0) != nil }) else { return nil }
        // The time can stand on its own line under the date.
        var text = lines[index]
        if !text.contains(":") {
            guard let time = lines[(index + 1)...].first(where: startsWithTime) else { return nil }
            text += ", " + time
        }
        guard let dates = EventParser.parseDates(text) else { return nil }
        if title.isEmpty {
            title = lines.first { $0 != location && EventParser.parseDates($0) == nil && !startsWithTime($0) } ?? t("Industria shift", "Industria-shift", "Shift Industria")
        }
        return Shift(title: title, start: dates.start, end: dates.end, location: location)
    }
}
