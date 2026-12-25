import Foundation

/// The site and KU Leuven both publish Leuven clock times.
let leuven = TimeZone(identifier: "Europe/Brussels")!

let leuvenCalendar: Calendar = {
    var calendar = Calendar(identifier: .gregorian)
    calendar.timeZone = leuven
    calendar.firstWeekday = 2
    return calendar
}()

func leuvenDate(_ year: Int, _ month: Int, _ day: Int, _ hour: Int = 0, _ minute: Int = 0) -> Date? {
    let parts = DateComponents(year: year, month: month, day: day, hour: hour, minute: minute)
    guard let date = leuvenCalendar.date(from: parts) else { return nil }
    // Calendar rolls 31 February over into March; treat that as invalid instead.
    let check = leuvenCalendar.dateComponents([.month, .day], from: date)
    return check.month == month && check.day == day ? date : nil
}

/// An activity published on app.industria.be.
struct IndustriaEvent: Codable, Identifiable, Equatable {
    let id: Int
    let title: String
    let start: Date
    /// Nil when the website gives no end time.
    let end: Date?
    let location: String?
    var details = ""
    var imageURL: URL?

    var url: URL { URL(string: "https://app.industria.be/activities/\(id)/")! }

    /// End used for sorting and overlap checks; events without one count as two hours.
    var effectiveEnd: Date { end ?? start.addingTimeInterval(2 * 3600) }
}

enum CalendarSource: String, CaseIterable, Codable {
    case timetable, toledo

    var label: String { self == .timetable ? t("timetable", "lessenrooster", "horaire") : t("Toledo calendar", "Toledo-agenda", "agenda Toledo") }
}

/// One item from a calendar link that the student added.
struct CalendarEntry: Codable, Identifiable, Equatable {
    let title: String
    let start: Date
    let end: Date
    let location: String?
    let source: CalendarSource
    var allDay = false

    var id: String { "\(source.rawValue)|\(title)|\(start.timeIntervalSince1970)|\(location ?? "")" }
}

/// The classes that overlap `event`. Deadlines and all-day items never count as a clash.
func clashes(_ event: IndustriaEvent, _ entries: [CalendarEntry]) -> [CalendarEntry] {
    entries.filter {
        $0.source == .timetable && !$0.allDay && $0.start < event.effectiveEnd && $0.end > event.start
    }
}

/// The calendar year in which the academic year of `day` started.
func academicYear(_ day: Date) -> Int {
    let parts = leuvenCalendar.dateComponents([.year, .month], from: day)
    return parts.month! >= 9 ? parts.year! : parts.year! - 1
}

/// One line of a day, either an Industria activity or something from the student's calendars.
enum DayItem: Identifiable {
    case activity(IndustriaEvent)
    case entry(CalendarEntry)
    case personal(PersonalItem)
    case shift(Shift)

    var id: String {
        switch self {
        case .activity(let event): return "event|\(event.id)"
        case .entry(let entry): return entry.id
        case .personal(let own): return "personal|\(own.id)"
        case .shift(let shift): return shift.id
        }
    }

    var start: Date {
        switch self {
        case .activity(let event): return event.start
        case .entry(let entry): return entry.start
        case .personal(let own): return own.start
        case .shift(let shift): return shift.start
        }
    }

    func occurs(on day: Date) -> Bool {
        let end: Date
        switch self {
        case .activity(let event): end = event.effectiveEnd
        case .entry(let entry): end = entry.end
        case .personal(let own): end = own.end
        case .shift(let shift): end = shift.end ?? shift.start
        }
        let dayStart = leuvenCalendar.startOfDay(for: day)
        let nextDay = leuvenCalendar.date(byAdding: .day, value: 1, to: dayStart)!
        return start < nextDay && (end > dayStart || start >= dayStart)
    }
}

/// Activities as published on app.industria.be on 25 December 2026. Shown until the first
/// successful refresh, so the app is useful on first launch without a connection.
let snapshotEvents: [IndustriaEvent] = {
    func image(_ name: String) -> URL? { URL(string: "https://app.industria.be/files/activities/\(name)") }
    return [
        IndustriaEvent(
            id: 53, title: "Industria Skitrip Les Sybelles 2027",
            start: leuvenDate(2027, 1, 29, 20)!, end: leuvenDate(2027, 2, 6, 12), location: "Les Sybelles",
            details: "Bus, six-day ski pass and accommodation for €754.", imageURL: image("Website_banner.png")),
        IndustriaEvent(
            id: 76, title: "Croque bevraging",
            start: leuvenDate(2027, 2, 9, 11)!, end: leuvenDate(2027, 2, 9, 15), location: "Atrium - Groep T",
            details: "Fill in the survey about your courses and show the confirmation at the stand for a reward."),
        IndustriaEvent(
            id: 30, title: "Tweedehands boekenverkoop 1",
            start: leuvenDate(2027, 2, 11, 9)!, end: nil, location: "Atrium - Groep T",
            details: "Sell your old books at the second-hand book sale.",
            imageURL: image("07852a03-4987-4b07-9964-e1838d2d5cbf.jpeg")),
        IndustriaEvent(
            id: 94, title: "Group T Jobfair by Industria 2027",
            start: leuvenDate(2027, 2, 16, 11, 11)!, end: leuvenDate(2027, 2, 16, 18), location: "Brabanthal",
            details: "Meet more than 120 companies, followed by a reception. Shuttle buses run from Groep T and C300 in Arenberg.",
            imageURL: image("ondernemersdag2024-67.jpg")),
        IndustriaEvent(
            id: 31, title: "Tweedehands boekenverkoop 2",
            start: leuvenDate(2027, 2, 23, 9)!, end: nil, location: "Atrium - Groep T",
            details: "Sell your old books at the second-hand book sale.",
            imageURL: image("ca09f9d8-0121-426d-b409-96cbbae6a228.jpeg")),
    ]
}()
