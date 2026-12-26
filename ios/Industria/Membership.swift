import Foundation
import SwiftSoup

/// Reads from the student's own account page on app.industria.be whether they are a member.
/// The Android app has the same parser in Membership.kt; change both together.
/// A member sees "Je bent lid voor het academiejaar 2026-2027." there; the other wordings are guesses.
/// It only says yes when the page clearly does. Any sign of the opposite, such as an offer to buy a membership, means unknown.
enum MembershipParser {
    /// The site only shows this link to people who may open its administration. The site itself checks that again.
    static func isAdmin(_ html: String) throws -> Bool { try SwiftSoup.parse(html).select("a[href=/admin/]").first() != nil }

    private static func words(_ pattern: String) -> NSRegularExpression {
        try! NSRegularExpression(pattern: #"(?<![\p{L}\d])(?:"# + pattern + #")(?![\p{L}\d])"#, options: .caseInsensitive)
    }

    private static let member = words("lid|lidmaatschap|lidmaatschapsstatus|lidmaatschapsjaar|member|membership")
    private static let against = words("geen|niet|nee|not|no|none|verlopen|vervallen|expired|inactief|inactive|koop|kopen|buy|word|worden|become|verleng|verlengen|renew")
    private static let active = words("actief|active|ja|yes|je bent lid|you are a member|you're a member")
    private static let years = try! NSRegularExpression(pattern: #"(?<!\d)(20\d\d)\s*[-–/]\s*(?:20)?(\d\d)(?!\d)"#)

    private static func matches(_ regex: NSRegularExpression, _ text: String) -> [NSTextCheckingResult] {
        regex.matches(in: text, range: NSRange(text.startIndex..., in: text))
    }

    /// The first year of the academic year that the membership is for, such as 2026 for 2026-2027, or nil when unknown.
    static func year(_ html: String, current: Int) throws -> Int? {
        let doc = try SwiftSoup.parse(html)
        guard let main = try doc.select("main").first() ?? doc.body() else { return nil }
        try main.select("nav, script, style, [class*=material-symbols]").remove()
        let lines = EventParser.textLines(main)
        // A label and its value can be on two lines.
        var parts: [String] = []
        for (index, line) in lines.enumerated() where !matches(member, line).isEmpty {
            parts.append(line + " " + (index + 1 < lines.count ? lines[index + 1] : ""))
        }
        if parts.contains(where: { !matches(against, $0).isEmpty }) { return nil }
        var found: [Int] = []
        for part in parts {
            for match in matches(years, part) {
                let text = part as NSString
                guard let first = Int(text.substring(with: match.range(at: 1))),
                      let second = Int(text.substring(with: match.range(at: 2))) else { continue }
                if (first + 1) % 100 == second { found.append(first) }
            }
        }
        if let latest = found.max() { return latest }
        return parts.contains(where: { !matches(active, $0).isEmpty }) ? current : nil
    }
}
