import Foundation
import UserNotifications

enum PlanKind: String, Codable, CaseIterable {
    case classes, shift, deadline, activity, personal, exam

    var label: String {
        switch self {
        case .classes: return t("Class", "Les", "Cours")
        case .shift: return t("Your shift", "Jouw shift", "Ton shift")
        case .deadline: return "Deadline"
        case .activity: return "Industria"
        case .personal: return t("Personal", "Persoonlijk", "Personnel")
        case .exam: return t("Exam", "Examen", "Examen")
        }
    }
}

/// Something that the student has to be at or finish, for the reminders.
struct PlanItem: Hashable {
    let kind: PlanKind
    let title: String
    let start: Date
    let location: String?
}

struct Reminder: Hashable {
    let at: Date
    let item: PlanItem
}

/// The Android app has the same rules in Plan.kt.
enum Plan {
    /// Items without a time get no reminder, so they are left out. `events` are only the activities
    /// that the student saved or signed up for.
    static func items(calendar: [CalendarEntry], shifts: [Shift], personal: [PersonalItem], events: [IndustriaEvent],
                      exams: [Exam] = [], now: Date, days: Int = 14) -> [PlanItem] {
        let until = leuvenCalendar.date(byAdding: .day, value: days, to: now)!
        let own = (0...days).flatMap { offset -> [PersonalItem] in
            let day = leuvenCalendar.date(byAdding: .day, value: offset, to: now)!
            return personal.compactMap { $0.on(day) }
        }
        var items = calendar.filter { !$0.allDay }.map {
            PlanItem(kind: $0.source == .timetable ? .classes : .deadline, title: $0.title, start: $0.start, location: $0.location)
        }
        items += shifts.map { PlanItem(kind: .shift, title: $0.title, start: $0.start, location: $0.location) }
        items += own.filter { !$0.allDay }.map { PlanItem(kind: $0.isExam ? .exam : .personal, title: $0.title, start: $0.start, location: $0.location) }
        items += exams.filter { !$0.allDay }.map { PlanItem(kind: .exam, title: $0.title, start: $0.start, location: $0.location) }
        items += events.map { PlanItem(kind: .activity, title: $0.title, start: $0.start, location: $0.location) }
        return Array(Set(items.filter { $0.start > now && $0.start < until })).sorted { ($0.start, $0.title) < ($1.start, $1.title) }
    }

    /// Reminders after `now`, soonest first. `minutes` holds the time before the start for each kind.
    static func reminders(_ items: [PlanItem], _ minutes: [PlanKind: Int], after now: Date) -> [Reminder] {
        items.compactMap { item in minutes[item.kind].map { Reminder(at: item.start.addingTimeInterval(Double(-60 * $0)), item: item) } }
            .filter { $0.at > now }.sorted { $0.at < $1.at }
    }

    /// Hands the reminders to the iPhone, which shows them also when the app is closed.
    static func schedule(_ reminders: [Reminder]) {
        let center = UNUserNotificationCenter.current()
        center.removeAllPendingNotificationRequests()
        // An iPhone keeps at most 64 for each app.
        for (index, reminder) in reminders.prefix(60).enumerated() {
            let wait = reminder.at.timeIntervalSinceNow
            guard wait > 0 else { continue }
            let item = reminder.item
            let content = UNMutableNotificationContent()
            content.title = item.title
            content.body = ["\(item.kind.label), \(item.start.relative(to: reminder.at)) \(item.start.clock)", item.location]
                .compactMap { $0 }.joined(separator: " · ")
            content.sound = .default
            center.add(UNNotificationRequest(
                identifier: "reminder-\(index)", content: content,
                trigger: UNTimeIntervalNotificationTrigger(timeInterval: wait, repeats: false)))
        }
    }
}
