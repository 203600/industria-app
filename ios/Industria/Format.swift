import Foundation

private func formatter(_ pattern: String, _ locale: String = "en_GB") -> DateFormatter {
    let formatter = DateFormatter()
    formatter.locale = Locale(identifier: locale)
    formatter.timeZone = leuven
    formatter.dateFormat = pattern
    return formatter
}

private let locales = ["en": "en_GB", "nl": "nl_BE", "fr": "fr_BE"]
private let shortFormats = locales.mapValues { formatter("EEE d MMM", $0) }
private let longFormats = locales.mapValues { formatter("EEEE d MMMM", $0) }
private let clockFormat = formatter("HH:mm")

extension Date {
    var short: String { shortFormats[Lang.shared.code]!.string(from: self) }
    var long: String { longFormats[Lang.shared.code]!.string(from: self) }
    var clock: String { clockFormat.string(from: self) }

    func daysAfter(_ day: Date) -> Int {
        leuvenCalendar.dateComponents(
            [.day], from: leuvenCalendar.startOfDay(for: day), to: leuvenCalendar.startOfDay(for: self)).day!
    }

    func relative(to today: Date) -> String {
        switch daysAfter(today) {
        case 0: return t("Today", "Vandaag", "Aujourd'hui")
        case 1: return t("Tomorrow", "Morgen", "Demain")
        default: return long.prefix(1).uppercased() + long.dropFirst()
        }
    }
}

extension IndustriaEvent {
    var dateText: String {
        let from = start.clock == "00:00" ? start.short : "\(start.short), \(start.clock)"
        guard let end else { return from }
        if end.daysAfter(start) == 0 || end.timeIntervalSince(start) < 12 * 3600 {
            return end.clock == "23:59" ? from : "\(from) – \(end.clock)"
        }
        return "\(start.short) – \(end.short)"
    }

    func countdown(_ now: Date) -> String {
        if start <= now { return t("Happening now", "Nu bezig", "En ce moment") }
        let minutes = Int(start.timeIntervalSince(now) / 60)
        switch start.daysAfter(now) {
        case 0: return minutes < 60 ? t("In \(max(1, minutes)) min", "Over \(max(1, minutes)) min", "Dans \(max(1, minutes)) min") : t("Today at \(start.clock)", "Vandaag om \(start.clock)", "Aujourd'hui à \(start.clock)")
        case 1: return t("Tomorrow", "Morgen", "Demain")
        case let days: return t("In \(days) days", "Over \(days) dagen", "Dans \(days) jours")
        }
    }
}
