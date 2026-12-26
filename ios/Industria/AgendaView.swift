import SwiftUI

struct AgendaView: View {
    @Environment(AppModel.self) private var model
    @Binding var tab: AppTab
    /// A day that the search wants to see.
    @Binding var show: Date?
    @State private var settingsOpen = false
    @State private var chosen: Date?
    @State private var week: Int? = 0
    @State private var showActivities = true
    @State private var showClasses = true
    @State private var showPersonal = true
    @State private var adding: PersonalItem?
    @State private var selected: IndustriaEvent?

    private var day: Date { chosen ?? model.today }
    private var monday: Date { leuvenCalendar.dateInterval(of: .weekOfYear, for: model.today)!.start }

    private func date(_ week: Int, _ offset: Int) -> Date {
        leuvenCalendar.date(byAdding: .day, value: week * 7 + offset, to: monday)!
    }

    private func go(_ date: Date) {
        chosen = leuvenCalendar.startOfDay(for: date)
        withAnimation { week = Int((Double(date.daysAfter(monday)) / 7).rounded(.down)) }
    }

    private func visible(_ day: Date) -> [DayItem] {
        model.items(on: day).filter {
            switch $0 {
            case .activity, .shift: return showActivities
            case .exam: return showClasses
            case .entry(let entry): return entry.source == .phone ? showPersonal : showClasses
            case .personal: return showPersonal
            }
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                PageTitle(title: "Agenda")
                Spacer()
                if day != model.today { Button(t("Today", "Vandaag", "Aujourd'hui")) { go(model.today) } }
                Button { settingsOpen = true } label: { Image(systemName: "gearshape.fill").font(.title3).padding(8) }
                    .accessibilityLabel(t("Agenda settings", "Instellingen agenda", "Réglages de l'agenda"))
            }
            .padding(.horizontal, 20)
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(spacing: 0) {
                    ForEach(-2..<30, id: \.self) { week in
                        HStack(spacing: 2) {
                            ForEach(0..<7, id: \.self) { offset in dayCell(date(week, offset)) }
                        }
                        .padding(.horizontal, 12).containerRelativeFrame(.horizontal)
                    }
                }
                .scrollTargetLayout()
            }
            .scrollTargetBehavior(.paging).scrollPosition(id: $week).frame(height: 82)

            ScrollView {
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Toggle("Industria", isOn: $showActivities)
                        Toggle(t("Classes", "Lessen", "Cours"), isOn: $showClasses)
                        Toggle(t("Personal", "Persoonlijk", "Personnel"), isOn: $showPersonal)
                    }
                    .toggleStyle(.button).buttonBorderShape(.capsule)
                    SectionTitle(day.relative(to: model.today))
                    let items = visible(day)
                    DayList(items: items, day: day) { selected = $0 }
                    if items.isEmpty {
                        Text(t("Nothing planned.", "Niets gepland.", "Rien de prévu.")).foregroundStyle(.secondary)
                        if showActivities, let next = model.upcoming.first(where: { $0.start.daysAfter(day) > 0 }) {
                            Button(t("Go to \(next.title), \(next.start.short)", "Ga naar \(next.title), \(next.start.short)", "Aller à \(next.title), \(next.start.short)")) { go(next.start) }
                        }
                    }
                    if !model.hasTimetable { Button(t("Add your class timetable", "Voeg je lessenrooster toe", "Ajoute ton horaire de cours")) { tab = .toledo } }
                }
                .frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal, 20).padding(.bottom, 90)
            }
        }
        .background(Color.page)
        .overlay(alignment: .bottomTrailing) {
            Button {
                let start = leuvenCalendar.date(bySettingHour: 18, minute: 0, second: 0, of: day)!
                adding = PersonalItem(title: "", start: start, end: start.addingTimeInterval(3600))
            } label: {
                Label(t("Add", "Toevoegen", "Ajouter"), systemImage: "plus").font(.headline).foregroundStyle(Color(.systemBackground))
                    .padding(.horizontal, 20).padding(.vertical, 16).background(Color.accentColor, in: Capsule())
            }
            .padding(20)
        }
        .onChange(of: show, initial: true) { _, day in if let day { go(day); show = nil } }
        .sheet(isPresented: $settingsOpen) { SettingsView(agendaOnly: true) }
        .sheet(item: $adding) { PersonalItemEditor(item: $0) }
        .sheet(item: $selected) { EventDetail(event: $0) }
    }

    private func dayCell(_ date: Date) -> some View {
        let isSelected = date == day
        let items = visible(date)
        let hasActivity = items.contains { if case .activity = $0 { return true } else if case .shift = $0 { return true } else { return false } }
        let hasExam = items.contains { if case .exam = $0 { return true } else { return false } }
        let hasEntry = items.contains { if case .entry(let entry) = $0 { return entry.source != .phone } else { return false } }
        let hasPersonal = items.contains {
            if case .personal = $0 { return true }
            if case .entry(let entry) = $0 { return entry.source == .phone }
            return false
        }
        let color: Color = isSelected ? Color(.systemBackground) : date == model.today ? .accentColor : .primary
        return Button { chosen = date } label: {
            VStack(spacing: 4) {
                Text(date.short.prefix(3)).font(.caption)
                Text("\(leuvenCalendar.component(.day, from: date))").font(.headline)
                HStack(spacing: 3) {
                    if hasActivity { Circle().fill(Color.logoRed).frame(width: 6) }
                    if hasExam { Circle().fill(Color.exam).frame(width: 6) }
                    if hasPersonal { Circle().fill(Color.personal).frame(width: 6) }
                    if hasEntry { Circle().fill(isSelected ? Color(.systemBackground) : .accentColor).frame(width: 6) }
                }
                .frame(height: 6)
            }
            .foregroundStyle(color).frame(maxWidth: .infinity).padding(.vertical, 8)
            .background(isSelected ? Color.accentColor : .clear, in: RoundedRectangle(cornerRadius: 16))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .accessibilityLabel(t("\(date.long), \(items.count) planned", "\(date.long), \(items.count) gepland", "\(date.long), \(items.count) prévus"))
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
