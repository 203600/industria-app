import Foundation
import SwiftSoup

/// A shift that Industria looks for people for. `taken` of the `places` have someone.
struct OpenShift: Hashable {
    let title: String
    let start: Date
    let end: Date?
    let activity: String
    let activityId: Int
    let description: String?
    let taken: Int
    let places: Int
    let points: Int?

    var free: Int { max(places - taken, 0) }
    var url: String { "\(Links.allShifts)?a=\(activityId)" }
}

/// Something to get for crew points.
struct Reward: Hashable {
    let title: String
    let description: String?
    let points: Int
}

/// Reads the pages with all shifts and the rewards on app.industria.be. The Android app has the
/// same parser in Crew.kt; change both together.
enum CrewParser {
    /// The numbers in the first match of `pattern`, or nil without a match.
    private static func numbers(_ pattern: String, _ text: String) -> [Int]? {
        let regex = try! NSRegularExpression(pattern: pattern, options: .caseInsensitive)
        guard let match = regex.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)) else { return nil }
        return (1..<match.numberOfRanges).compactMap { Range(match.range(at: $0), in: text).flatMap { Int(text[$0]) } }
    }

    private static func text(_ element: Element, _ selector: String) throws -> String? {
        try element.select(selector).first()?.text().trimmingCharacters(in: .whitespaces).nonEmpty
    }

    /// The shifts of the activity `id`, from the page that shows only that one.
    static func shifts(_ html: String, id: Int) throws -> [OpenShift] {
        var shifts: [OpenShift] = []
        for card in try SwiftSoup.parse(html).select("main article.shifts-mobile-card") {
            guard let shift = try ShiftParser.card(card) else { continue }
            let lines = try card.select("p").map { try $0.text().trimmingCharacters(in: .whitespaces) }
            guard let index = lines.firstIndex(where: { numbers(#"^(\d+)\s*/\s*(\d+)(?!\d|/)"#, $0) != nil }),
                  let count = numbers(#"^(\d+)\s*/\s*(\d+)(?!\d|/)"#, lines[index]), count.count == 2 else { continue }
            let about = lines.enumerated().filter { $0.offset != index && !$0.element.isEmpty && !ShiftParser.hasCardTime($0.element) }.map(\.element)
            let open = OpenShift(
                title: try text(card, "h1, h2, h3, h4") ?? shift.title, start: shift.start, end: shift.end,
                activity: try text(card, ".card-body > div.small") ?? "", activityId: id,
                description: about.joined(separator: "\n").nonEmpty,
                taken: count[0], places: count[1], points: numbers(#"(\d+)\s*(?:pt|punt|point)"#, lines[index])?.first)
            if !shifts.contains(open) { shifts.append(open) }
        }
        return shifts
    }

    /// Cheapest first.
    static func rewards(_ html: String) throws -> [Reward] {
        try SwiftSoup.parse(html).select("main .reward-card").compactMap { card in
            guard let title = try text(card, ".reward-card__title"),
                  let points = try text(card, ".reward-card__points-badge").flatMap({ numbers(#"(\d+)"#, $0)?.first }) else { return nil }
            return Reward(title: title, description: try text(card, ".card-body > p"), points: points)
        }
        .sorted { $0.points < $1.points }
    }
}

private extension String {
    var nonEmpty: String? { isEmpty ? nil : self }
}
