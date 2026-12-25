import Foundation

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
