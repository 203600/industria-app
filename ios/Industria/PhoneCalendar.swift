import EventKit
import SwiftUI

/// Reads the calendars that the student chose on the iPhone itself. Nothing of it leaves the phone.
enum PhoneCalendars {
    private static let store = EKEventStore()

    static var allowed: Bool { EKEventStore.authorizationStatus(for: .event) == .fullAccess }

    static func ask() async -> Bool { (try? await store.requestFullAccessToEvents()) ?? false }

    static func list() -> [EKCalendar] {
        allowed ? store.calendars(for: .event).sorted { $0.title.localizedCompare($1.title) == .orderedAscending } : []
    }

    static func entries(_ chosen: Set<String>, from: Date, to: Date) -> [CalendarEntry] {
        guard allowed else { return [] }
        let calendars = store.calendars(for: .event).filter { chosen.contains($0.calendarIdentifier) }
        // An empty list would mean every calendar.
        guard !calendars.isEmpty else { return [] }
        return store.events(matching: store.predicateForEvents(withStart: from, end: to, calendars: calendars)).map {
            let title = $0.title ?? "", place = $0.location ?? ""
            return CalendarEntry(title: title.isEmpty ? "–" : title, start: $0.startDate, end: $0.endDate, location: place.isEmpty ? nil : place, source: .phone, allDay: $0.isAllDay)
        }
    }
}

/// Chooses the calendars, in the app's settings.
struct PhoneCalendarSection: View {
    @Environment(AppModel.self) private var model
    @State private var allowed = PhoneCalendars.allowed
    @State private var refused = false

    var body: some View {
        Section {
            if allowed {
                let calendars = PhoneCalendars.list()
                if calendars.isEmpty { Text(t("There are no calendars on this phone.", "Er staan geen agenda's op deze telefoon.", "Il n'y a pas d'agenda sur ce téléphone.")) }
                ForEach(calendars, id: \.calendarIdentifier) { calendar in
                    Toggle(calendar.title, isOn: Binding(
                        get: { model.settings.phoneCalendars.contains(calendar.calendarIdentifier) },
                        set: { if $0 { model.settings.phoneCalendars.insert(calendar.calendarIdentifier) } else { model.settings.phoneCalendars.remove(calendar.calendarIdentifier) } }))
                }
            } else {
                Button(t("Choose calendars", "Agenda's kiezen", "Choisir des agendas")) {
                    Task {
                        allowed = await PhoneCalendars.ask()
                        refused = !allowed
                    }
                }
                if refused { Text(t("Allow the calendar for Industria in your iPhone's settings.", "Sta de agenda voor Industria toe in de instellingen van je iPhone.", "Autorise l'agenda pour Industria dans les réglages de ton iPhone.")).foregroundStyle(.red) }
            }
        } header: {
            Text(t("Your phone's calendars", "Agenda's op je telefoon", "Agendas de ton téléphone"))
        } footer: {
            Text(t("Shows appointments from other calendars, such as Google Calendar, between your classes. They stay on your phone.",
                   "Toont afspraken uit andere agenda's, zoals Google Agenda, tussen je lessen. Ze blijven op je telefoon.",
                   "Montre les rendez-vous d'autres agendas, comme Google Agenda, entre tes cours. Ils restent sur ton téléphone."))
        }
    }
}
