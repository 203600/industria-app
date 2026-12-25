import SwiftUI

/// Something the student put in the agenda. It only exists on this phone.
struct PersonalItem: Codable, Identifiable, Equatable {
    var id = UUID()
    var title: String
    /// For an item that takes all day, only the dates of `start` and `end` count.
    var start: Date
    var end: Date
    var location: String?
    var allDay = false
    var weekly = false

    /// This item as it falls on `day`, or nil when it does not.
    func on(_ day: Date) -> PersonalItem? {
        let weeks = weekly ? max(0, Int((Double(day.daysAfter(start)) / 7).rounded(.down))) : 0
        var item = self
        item.start = leuvenCalendar.date(byAdding: .day, value: weeks * 7, to: start)!
        item.end = leuvenCalendar.date(byAdding: .day, value: weeks * 7, to: end)!
        let days = day.daysAfter(item.start)
        return days == 0 || (days > 0 && item.end > leuvenCalendar.startOfDay(for: day)) ? item : nil
    }
}

/// Adds an agenda item, or changes one.
struct PersonalItemEditor: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State var item: PersonalItem

    private var exists: Bool { model.personal.contains { $0.id == item.id } }
    private var title: String { item.title.trimmingCharacters(in: .whitespaces) }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("What", text: $item.title)
                    TextField("Where (optional)", text: Binding(get: { item.location ?? "" }, set: { item.location = $0.isEmpty ? nil : $0 }))
                }
                Section {
                    Toggle("All day", isOn: $item.allDay)
                    DatePicker("From", selection: Binding(get: { item.start }, set: move),
                               displayedComponents: item.allDay ? .date : [.date, .hourAndMinute])
                    if !item.allDay { DatePicker("To", selection: $item.end, in: item.start...) }
                    Toggle("Repeat every week", isOn: $item.weekly)
                }
                if exists {
                    Button(item.weekly ? "Delete every week" : "Delete", role: .destructive) {
                        model.deletePersonal(item.id)
                        dismiss()
                    }
                }
            }
            .environment(\.timeZone, leuven)
            .navigationTitle(exists ? "Change agenda item" : "New agenda item").navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) { Button("Save", action: save).disabled(title.isEmpty) }
            }
        }
    }

    /// Moving the start keeps the length.
    private func move(to start: Date) {
        item.end = start.addingTimeInterval(item.end.timeIntervalSince(item.start))
        item.start = start
    }

    private func save() {
        item.title = title
        if item.allDay {
            item.start = leuvenCalendar.startOfDay(for: item.start)
            item.end = leuvenCalendar.date(bySettingHour: 23, minute: 59, second: 0, of: item.start)!
        }
        model.savePersonal(item)
        dismiss()
    }
}
