import Foundation

private func formatter(_ pattern: String) -> DateFormatter {
    let formatter = DateFormatter()
    formatter.locale = Locale(identifier: "en_GB")
    formatter.timeZone = leuven
    formatter.dateFormat = pattern
    return formatter
}

private let shortFormat = formatter("EEE d MMM")
private let longFormat = formatter("EEEE d MMMM")
private let clockFormat = formatter("HH:mm")

extension Date {
    var short: String { shortFormat.string(from: self) }
    var long: String { longFormat.string(from: self) }
    var clock: String { clockFormat.string(from: self) }

    func daysAfter(_ day: Date) -> Int {
        leuvenCalendar.dateComponents(
            [.day], from: leuvenCalendar.startOfDay(for: day), to: leuvenCalendar.startOfDay(for: self)).day!
    }

    func relative(to today: Date) -> String {
        switch daysAfter(today) {
        case 0: return "Today"
        case 1: return "Tomorrow"
        default: return long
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
        if start <= now { return "Happening now" }
        let minutes = Int(start.timeIntervalSince(now) / 60)
        switch start.daysAfter(now) {
        case 0: return minutes < 60 ? "In \(max(1, minutes)) min" : "Today at \(start.clock)"
        case 1: return "Tomorrow"
        case let days: return "In \(days) days"
        }
    }
}
