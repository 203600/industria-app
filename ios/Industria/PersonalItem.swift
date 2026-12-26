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
    /// Optional, because items from before version 0.21.0 don't have it.
    var exam: Bool?

    var isExam: Bool { exam == true }
    var asExam: Exam { Exam(title: title, start: start, end: end > start ? end : nil, location: location, allDay: allDay, personalId: id) }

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
                    TextField(t("What", "Wat", "Quoi"), text: $item.title)
                    TextField(t("Where (optional)", "Waar (optioneel)", "Où (facultatif)"), text: Binding(get: { item.location ?? "" }, set: { item.location = $0.isEmpty ? nil : $0 }))
                }
                Section {
                    Toggle(t("All day", "Hele dag", "Toute la journée"), isOn: $item.allDay)
                    DatePicker(t("From", "Van", "De"), selection: Binding(get: { item.start }, set: move),
                               displayedComponents: item.allDay ? .date : [.date, .hourAndMinute])
                    if !item.allDay { DatePicker(t("To", "Tot", "À"), selection: $item.end, in: item.start...) }
                    Toggle(t("This is an exam", "Dit is een examen", "C'est un examen"), isOn: Binding(get: { item.isExam }, set: { item.exam = $0; if $0 { item.weekly = false } }))
                    if !item.isExam { Toggle(t("Repeat every week", "Elke week herhalen", "Répéter chaque semaine"), isOn: $item.weekly) }
                }
                if exists {
                    Button(item.weekly ? t("Delete every week", "Elke week verwijderen", "Supprimer chaque semaine") : t("Delete", "Verwijderen", "Supprimer"), role: .destructive) {
                        model.deletePersonal(item.id)
                        dismiss()
                    }
                }
            }
            .environment(\.timeZone, leuven)
            .navigationTitle(exists ? t("Change agenda item", "Agenda-item wijzigen", "Modifier l'élément d'agenda") : t("New agenda item", "Nieuw in je agenda", "Nouvel élément d'agenda")).navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(t("Cancel", "Annuleren", "Annuler")) { dismiss() } }
                ToolbarItem(placement: .confirmationAction) { Button(t("Save", "Bewaren", "Enregistrer"), action: save).disabled(title.isEmpty) }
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
