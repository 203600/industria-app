import Foundation

private func formatter(_ pattern: String, _ locale: String = "en_GB") -> DateFormatter {
    let formatter = DateFormatter()
    formatter.locale = Locale(identifier: locale)
    formatter.timeZone = leuven
    formatter.dateFormat = pattern
    return formatter
}

private let shortFormat = formatter("EEE d MMM")
private let longFormat = formatter("EEEE d MMMM")
private let shortDutch = formatter("EEE d MMM", "nl_BE")
private let longDutch = formatter("EEEE d MMMM", "nl_BE")
private let clockFormat = formatter("HH:mm")

extension Date {
    var short: String { (Lang.shared.dutch ? shortDutch : shortFormat).string(from: self) }
    var long: String { (Lang.shared.dutch ? longDutch : longFormat).string(from: self) }
    var clock: String { clockFormat.string(from: self) }

    func daysAfter(_ day: Date) -> Int {
        leuvenCalendar.dateComponents(
            [.day], from: leuvenCalendar.startOfDay(for: day), to: leuvenCalendar.startOfDay(for: self)).day!
    }

    func relative(to today: Date) -> String {
        switch daysAfter(today) {
        case 0: return t("Today", "Vandaag")
        case 1: return t("Tomorrow", "Morgen")
        default: return Lang.shared.dutch ? long.prefix(1).uppercased() + long.dropFirst() : long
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
        if start <= now { return t("Happening now", "Nu bezig") }
        let minutes = Int(start.timeIntervalSince(now) / 60)
        switch start.daysAfter(now) {
        case 0: return minutes < 60 ? t("In \(max(1, minutes)) min", "Over \(max(1, minutes)) min") : t("Today at \(start.clock)", "Vandaag om \(start.clock)")
        case 1: return t("Tomorrow", "Morgen")
        case let days: return t("In \(days) days", "Over \(days) dagen")
        }
    }
}
