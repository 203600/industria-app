import Foundation
import SwiftSoup

enum RecupRole: Int, CaseIterable {
    case bar, steward, dj, photographer

    var label: String {
        switch self {
        case .bar: return t("Bartender", "Tapper", "Bar")
        case .steward: return "Steward"
        case .dj: return "DJ"
        case .photographer: return t("Photographer", "Fotograaf", "Photographe")
        }
    }
}

/// Free places for one role at one time. `from` is nil when the list gives no hours, `to` when it only says "...".
struct RecupShift: Hashable {
    let role: RecupRole
    let from: String?
    let to: String?
    var free = 1

    var hours: String? {
        guard let from else { return nil }
        return to.map { "\(from) – \($0)" } ?? t("from \(from)", "vanaf \(from)", "à partir de \(from)")
    }
}

/// An evening at Recup. `party` is the name of the party, when the list has one.
struct RecupDay: Hashable, Identifiable {
    let date: Date
    let party: String?
    var free: [RecupShift]
    var id: Date { date }
}

/// Who to message for a shift.
struct RecupContact: Equatable {
    let name: String
    let url: String
}

/// Recup's shift list is a public Google Sheet, filled in by hand. It holds the names of the volunteers.
/// The app only counts the empty places, and doesn't keep or show those names. Recup.kt has the same parser.
enum RecupList {
    private static let sheet = "https://docs.google.com/spreadsheets/d/1HJNiYIYjEe56jF3qs8qugbwaF-8y2JlM/htmlview"
    static let prices = "https://fakbarrecup.be/index.php/prijslijst"
    static let instagram = "https://www.instagram.com/fakbar_recup/"

    static func load(from today: Date) async throws -> ([RecupDay], RecupContact) {
        var days: [RecupDay] = []
        for tab in captures(#"gid: "(\d+)""#, try await Web.text(URL(string: sheet)!)) {
            days += try parse(try await Web.text(URL(string: "\(sheet)/sheet?headers=true&gid=\(tab)")!))
        }
        if days.isEmpty { throw Web.Failure() }
        let help = try? await Web.text(URL(string: "https://fakbarrecup.be/index.php/help-mee")!)
        let coordinator = help.flatMap { try? contact($0) }
        return (days.filter { $0.date >= today }.sorted { $0.date < $1.date },
                coordinator ?? RecupContact(name: "Recup", url: "https://m.me/FakbarRecup"))
    }

    /// Recup's site links the volunteer coordinator's Facebook page.
    static func contact(_ html: String) throws -> RecupContact? {
        let page = try SwiftSoup.parse(html)
        let links = try page.select("a[href*=facebook.com/]").array()
        let link = try links.first(where: { try $0.text().lowercased().contains("messenger") })?.attr("href")
        guard let user = captures(#"facebook\.com/([\w.]+)/?$"#, link ?? "").first,
              let name = captures(#"berichtje naar (\p{L}+)"#, try page.text()).first else { return nil }
        return RecupContact(name: name, url: "https://m.me/\(user)")
    }

    private static func captures(_ pattern: String, _ text: String) -> [String] {
        try! NSRegularExpression(pattern: pattern).matches(in: text, range: NSRange(text.startIndex..., in: text))
            .compactMap { Range($0.range(at: 1), in: text).map { String(text[$0]) } }
    }

    private static let weekdays = ["zondag", "maandag", "dinsdag", "woensdag", "donderdag", "vrijdag", "zaterdag"]
    private static let months = [["jan"], ["feb"], ["mrt", "mar", "maa"], ["apr"], ["mei", "may"], ["jun"], ["jul"], ["aug"], ["sep"],
                                 ["okt", "oct"], ["nov"], ["dec"]]

    /// Each evening is a block of cells: the weekday with the date below it, then a column with the roles,
    /// then a column with one row per place. A place is free when its cell is empty.
    static func parse(_ html: String) throws -> [RecupDay] {
        let rows = try SwiftSoup.parse(html).select("table tr").array().map { row in
            try row.select("td").array().map { try $0.text().trimmingCharacters(in: .whitespaces) }
        }
        func cell(_ row: Int, _ column: Int) -> String {
            rows.indices.contains(row) && rows[row].indices.contains(column) ? rows[row][column] : ""
        }
        // The list writes the academic year as '26-'27. A tab without it has no shifts.
        guard let short = rows.prefix(3).joined().compactMap({ captures(#"['’](\d\d)\s*-\s*['’]\d\d"#, $0).first }).first,
              let year = Int(short).map({ 2000 + $0 }) else { return [] }

        var starts: [(top: Int, column: Int, weekday: Int)] = []
        for (top, row) in rows.enumerated() {
            for (column, text) in row.enumerated() {
                if let index = weekdays.firstIndex(of: text.lowercased()) { starts.append((top, column, index + 1)) }
            }
        }
        return starts.compactMap { start in
            let (top, column) = (start.top, start.column)
            guard let date = date(cell(top + 1, column), start.weekday, year) else { return nil }
            let next = starts.filter { $0.column == column && $0.top > top }.map(\.top).min() ?? rows.count
            guard let bottom = (top..<next).last(where: { !cell($0, column + 1).isEmpty }) else { return nil }

            var free: [RecupShift] = []
            var label = ""
            for row in top...bottom {
                if !cell(row, column + 1).isEmpty { label = cell(row, column + 1) }
                guard cell(row, column + 2).isEmpty, let place = shift(label) else { continue }
                if let same = free.firstIndex(where: { ($0.role, $0.from, $0.to) == (place.role, place.from, place.to) }) {
                    free[same].free += 1
                } else {
                    free.append(place)
                }
            }
            return RecupDay(date: date, party: party((top...bottom).map { cell($0, column + 2) },
                                                     top + 2 <= bottom ? (top + 2...bottom).map { cell($0, column) } : []), free: free)
        }
    }

    /// The year isn't shown with the date. When the weekday doesn't fit, the date has a typing error and the weekday counts.
    private static func date(_ text: String, _ weekday: Int, _ year: Int) -> Date? {
        let parts = text.lowercased().split(separator: " ")
        guard parts.count >= 2, let day = Int(parts[0]), let month = months.firstIndex(where: { $0.contains(String(parts[1].prefix(3))) }),
              let date = leuvenDate(month + 1 >= 8 ? year : year + 1, month + 1, day) else { return nil }
        let off = ((weekday - leuvenCalendar.component(.weekday, from: date)) % 7 + 7) % 7
        return leuvenCalendar.date(byAdding: .day, value: off > 3 ? off - 7 : off, to: date)
    }

    private static func shift(_ label: String) -> RecupShift? {
        let text = label.lowercased()
        let role: RecupRole
        if text.hasPrefix("tapper") { role = .bar }
        else if text.hasPrefix("steward") { role = .steward }
        else if text.hasPrefix("dj") { role = .dj }
        else if text.hasPrefix("foto") { role = .photographer }
        else { return nil }
        let times = captures(#"(\d{1,2}[:u](?:\d{2})?)"#, text).compactMap { time -> String? in
            let parts = time.split(whereSeparator: { ":u".contains($0) }).compactMap { Int($0) }
            return parts.first.map { String(format: "%02d:%02d", $0 % 24, parts.count > 1 ? parts[1] : 0) }
        }
        return RecupShift(role: role, from: times.first, to: times.dropFirst().first)
    }

    /// A party is written over every place of the evening, or in capitals below the date.
    /// Volunteers' names are never written like that, so they can't end up here.
    private static func party(_ places: [String], _ notes: [String]) -> String? {
        var name = notes.first { $0.count >= 7 && $0 == $0.uppercased() && $0.contains(where: \.isLetter) }
        if let first = places.first, !first.isEmpty, places.count >= 4, places.allSatisfy({ $0 == first }) { name = first }
        guard let name, name != "FAKTEAM", name.range(of: "gesloten|vakantie", options: [.regularExpression, .caseInsensitive]) == nil else { return nil }
        return name
    }
}
