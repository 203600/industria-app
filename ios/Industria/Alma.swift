import Foundation
import SwiftSoup

struct Dish: Hashable {
    let name: String
    let category: String
    /// Prices for KU Leuven students and staff, other students, and everyone else.
    let prices: [String]
    let labels: [String]
    let imageURL: URL?
}

/// A day's menu, and the days that the restaurant opens, like 2027-01-04.
struct AlmaDay {
    let menu: [Dish]
    let dates: [String]
}

/// The day's menu from the public pages of alma.be. The Android app has the same parser in Alma.kt.
enum Alma {
    static let restaurants = [
        ("groep-t", "Groep T"), ("alma-1", "Alma 1"), ("alma-2", "Alma 2"), ("alma-3", "Alma 3"),
        ("alma-gasthuisberg", "Gasthuisberg"), ("alma-quadrivium", "Quadrivium"), ("de-moete", "De Moete"),
        ("t-academisch-kwartier", "'t Academisch Kwartier"), ("esat2", "ESAT"), ("kulak-restaurant", "KULAK"),
    ]

    /// Pages of this session. Alma refuses visitors who ask for many pages at once.
    @MainActor private static var loaded: [String: AlmaDay] = [:]

    @MainActor
    static func day(_ restaurant: String, _ day: Date) async throws -> AlmaDay {
        let link = "https://www.alma.be/nl/restaurants/\(restaurant)?date=\(code(day))"
        if let page = loaded[link] { return page }
        var waits = [3, 6]
        while true {
            do {
                let html = try await Web.text(URL(string: link)!)
                let page = AlmaDay(menu: try parse(html), dates: try dates(html))
                loaded[link] = page
                return page
            } catch is SiteBusy where !waits.isEmpty {
                try await Task.sleep(for: .seconds(waits.removeFirst()))
            }
        }
    }

    /// The first day from `today` that has a menu, with that menu. Nil when nothing is planned.
    @MainActor
    static func nextMenu(_ restaurant: String, from today: Date) async throws -> (Date, [Dish])? {
        let page = try await day(restaurant, today)
        if !page.menu.isEmpty { return (today, page.menu) }
        // The page lists the days that Alma opens. One without a menu yet can be among them.
        for next in page.dates.filter({ $0 > code(today) }).sorted().prefix(4) {
            let parts = next.split(separator: "-").compactMap { Int($0) }
            guard let date = leuvenDate(parts[0], parts[1], parts[2]) else { continue }
            let menu = try await day(restaurant, date).menu
            if !menu.isEmpty { return (date, menu) }
        }
        return nil
    }

    private static func code(_ day: Date) -> String {
        let parts = leuvenCalendar.dateComponents([.year, .month, .day], from: day)
        return String(format: "%04d-%02d-%02d", parts.year!, parts.month!, parts.day!)
    }

    static func dates(_ html: String) throws -> [String] {
        let list = try SwiftSoup.parse(html).select("[data-dates]").first()?.attr("data-dates") ?? ""
        return (try? JSONDecoder().decode([String].self, from: Data(list.utf8))) ?? []
    }

    static func parse(_ html: String) throws -> [Dish] {
        var category = ""
        var dishes: [Dish] = []
        for element in try SwiftSoup.parse(html).select(".text-custom-title[id], .js-menu") {
            guard element.hasClass("js-menu") else {
                category = try element.text().replacingOccurrences(of: #"\s*\(\d+\)$"#, with: "", options: .regularExpression)
                continue
            }
            guard let name = try element.select("h4").first()?.text() else { continue }
            var labels: [String] = []
            for icon in try element.select("div.absolute img") {
                // The second group of icons is the climate score, whose names mean little on their own.
                let source = try icon.attr("src"), label = try icon.attr("alt")
                if source.contains("Iconen") || source.contains("label"), !labels.contains(label) { labels.append(label) }
            }
            let image = try element.select("picture source[srcset], picture img[srcset]").first()?.attr("srcset")
            dishes.append(Dish(
                name: name, category: category,
                prices: try ["kul", "notKul", "other"].compactMap {
                    try element.select(".js-price[data-type=\($0)]").first()?.text().replacingOccurrences(of: " ", with: "")
                },
                labels: labels,
                imageURL: image?.split(separator: " ").first.flatMap { URL(string: "https://www.alma.be\($0)") }))
        }
        return dishes
    }
}
