import EventKitUI
import SwiftUI

struct EventsView: View {
    private enum Filter: CaseIterable {
        case all, saved, signedUp, free

        var label: String {
            switch self {
            case .all: return t("All", "Alles", "Tout")
            case .saved: return t("Saved", "Bewaard", "Enregistrées")
            case .signedUp: return t("Signed up", "Ingeschreven", "Inscrit")
            case .free: return t("Free", "Gratis", "Gratuit")
            }
        }
    }

    @Environment(AppModel.self) private var model
    @State private var query = ""
    @FocusState private var searching: Bool
    @State private var filter = Filter.all
    @State private var selected: IndustriaEvent?

    private var shown: [IndustriaEvent] {
        let text = query.trimmingCharacters(in: .whitespaces)
        return model.upcoming.filter { event in
            let matches = text.isEmpty || [event.title, event.location ?? "", event.details]
                .contains { $0.localizedCaseInsensitiveContains(text) }
            switch filter {
            case .all: return matches
            case .saved: return matches && model.savedIds.contains(event.id)
            case .signedUp: return matches && model.signUps?.contains(event.id) == true
            case .free: return matches && clashes(event, model.calendar).isEmpty
            }
        }
    }

    private var filters: [Filter] {
        Filter.allCases.filter {
            switch $0 {
            case .free: return model.hasTimetable
            case .signedUp: return model.signUps != nil
            default: return true
            }
        }
    }

    private var subtitle: String {
        guard let updated = model.eventsUpdated else { return t("From the website on 25 December. Pull down to refresh.", "Van de website op 25 december. Trek omlaag om te vernieuwen.", "Du site web, le 25 décembre. Tire vers le bas pour actualiser.") }
        return t("Updated \(updated.daysAfter(model.today) == 0 ? "today" : updated.long) at \(updated.clock)", "Bijgewerkt: \(updated.daysAfter(model.today) == 0 ? "vandaag" : updated.long) om \(updated.clock)", "Mis à jour : \(updated.daysAfter(model.today) == 0 ? "today" : updated.long) à \(updated.clock)")
    }

    private var emptyText: String {
        if !query.isEmpty { return t("Nothing matches “\(query)”.", "Niets gevonden voor “\(query)”.", "Aucun résultat pour « \(query) ».") }
        switch filter {
        case .all: return t("No upcoming activities on the website right now.", "Er staan nu geen komende activiteiten op de website.", "Aucune activité à venir sur le site pour le moment.")
        case .saved: return t("Save an activity with the bookmark and it shows up here.", "Bewaar een activiteit met de bladwijzer en ze verschijnt hier.", "Enregistre une activité avec le signet et elle apparaîtra ici.")
        case .signedUp: return t("You haven't signed up for any upcoming activity.", "Je bent niet ingeschreven voor een komende activiteit.", "Tu n'es inscrit à aucune activité à venir.")
        case .free: return t("Every upcoming activity overlaps a class.", "Elke komende activiteit overlapt met een les.", "Toutes les activités à venir chevauchent un cours.")
        }
    }

    var body: some View {
        Page(title: "Events", subtitle: subtitle) {
            HStack {
                Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
                TextField(t("Search activities", "Zoek activiteiten", "Chercher une activité"), text: $query).autocorrectionDisabled().focused($searching)
                if !query.isEmpty {
                    Button(t("Clear search", "Zoekopdracht wissen", "Effacer la recherche"), systemImage: "xmark.circle.fill") { query = "" }
                        .labelStyle(.iconOnly).foregroundStyle(.secondary)
                }
            }
            .padding(12).background(Color.card, in: RoundedRectangle(cornerRadius: 14))
            Picker("Filter", selection: $filter) {
                ForEach(filters, id: \.self) { Text($0.label) }
            }
            .pickerStyle(.segmented)
            if shown.isEmpty { Text(emptyText).foregroundStyle(.secondary).padding(.vertical, 12) }
            ForEach(shown) { event in
                EventCard(event: event) { searching = false; selected = event }
            }
        }
        .scrollDismissesKeyboard(.immediately)
        .refreshable { await model.refresh() }
        .sheet(item: $selected) { EventDetail(event: $0) }
    }
}

struct EventCard: View {
    let event: IndustriaEvent
    let onOpen: () -> Void

    var body: some View {
        HStack(spacing: 4) {
            Button(action: onOpen) { row }.buttonStyle(.plain)
            SaveButton(event: event)
        }
        .cardStyle()
    }

    private var row: some View {
        HStack(spacing: 12) {
            VStack {
                Text(event.start.short.split(separator: " ")[1]).font(.title3.bold())
                Text(event.start.short.split(separator: " ")[2]).font(.caption)
            }
            .frame(width: 54, height: 54).background(Color.accentColor.opacity(0.15), in: RoundedRectangle(cornerRadius: 14))
            VStack(alignment: .leading, spacing: 2) {
                Text(event.title).font(.headline)
                Text([event.dateText, event.location].compactMap { $0 }.joined(separator: "\n"))
                    .font(.caption).foregroundStyle(.secondary)
                SignedUpPill(event: event).padding(.top, 2)
                ClashPill(event: event).padding(.top, 2)
            }
            Spacer(minLength: 0)
        }
        .multilineTextAlignment(.leading).contentShape(Rectangle())
    }
}

private struct SaveButton: View {
    @Environment(AppModel.self) private var model
    let event: IndustriaEvent

    var body: some View {
        let saved = model.savedIds.contains(event.id)
        Button { model.toggleSaved(event.id) } label: {
            Image(systemName: saved ? "bookmark.fill" : "bookmark").font(.title3).frame(width: 44, height: 44)
        }
        .accessibilityLabel(saved ? t("Remove \(event.title) from saved", "\(event.title) uit bewaard halen", "Retirer \(event.title) des activités enregistrées") : t("Save \(event.title)", "\(event.title) bewaren", "Enregistrer \(event.title)"))
    }
}

struct EventDetail: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    let event: IndustriaEvent
    @State private var page: WebPage?
    @State private var addingToCalendar = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    if event.imageURL != nil {
                        EventImage(event: event).frame(height: 190).clipShape(RoundedRectangle(cornerRadius: 18))
                    }
                    HStack(alignment: .top) {
                        Text(event.title).font(.title2.bold())
                        Spacer()
                        SaveButton(event: event)
                    }
                    Text([event.dateText, event.location].compactMap { $0 }.joined(separator: "\n")).foregroundStyle(.secondary)
                    SignedUpPill(event: event)
                    ClashPill(event: event)
                    ForEach(clashes(event, model.calendar).prefix(4)) { lesson in
                        Text("\(lesson.start.short), \(lesson.start.clock) – \(lesson.end.clock): \(lesson.title)").font(.caption)
                    }
                    if !event.details.isEmpty { Text(event.details) }
                    Button { page = WebPage(url: event.url) } label: {
                        Text(t("Details and sign-up on Industria", "Details en inschrijven bij Industria", "Détails et inscription sur Industria")).frame(maxWidth: .infinity).foregroundStyle(Color(.systemBackground))
                    }
                    .buttonStyle(.borderedProminent).controlSize(.large)
                    HStack {
                        Button(t("Add to calendar", "In agenda zetten", "Ajouter au calendrier"), systemImage: "calendar.badge.plus") { addingToCalendar = true }
                        ShareLink(item: event.url, message: Text("\(event.title)\n\(event.dateText)"))
                    }
                    .buttonStyle(.bordered)
                }
                .padding(20)
            }
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(t("Done", "Klaar", "OK")) { dismiss() } } }
        }
        .opens($page)
        .sheet(isPresented: $addingToCalendar) { CalendarEditor(event: event).ignoresSafeArea() }
    }
}

/// Apple's own "new event" screen. It runs outside the app, so no calendar permission is needed.
private struct CalendarEditor: UIViewControllerRepresentable {
    let event: IndustriaEvent
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> EKEventEditViewController {
        let store = EKEventStore()
        let item = EKEvent(eventStore: store)
        item.title = event.title
        item.startDate = event.start
        item.endDate = event.effectiveEnd
        item.timeZone = leuven
        item.location = event.location
        item.url = event.url
        let editor = EKEventEditViewController()
        editor.eventStore = store
        editor.event = item
        editor.editViewDelegate = context.coordinator
        return editor
    }

    func updateUIViewController(_ controller: EKEventEditViewController, context: Context) {}
    func makeCoordinator() -> Coordinator { Coordinator { dismiss() } }

    final class Coordinator: NSObject, EKEventEditViewDelegate {
        private let done: () -> Void
        init(done: @escaping () -> Void) { self.done = done }
        func eventEditViewController(_ controller: EKEventEditViewController, didCompleteWith action: EKEventEditViewAction) { done() }
    }
}
