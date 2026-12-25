import SwiftUI

struct RecupView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.openURL) private var openURL
    let onAbout: () -> Void
    @State private var role: RecupRole?
    @State private var page: WebPage?

    /// A night at the bar runs until 5 in the morning.
    private var tonight: Date { leuvenCalendar.startOfDay(for: model.now.addingTimeInterval(-5 * 3600)) }

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 10) {
                HStack {
                    Button(t("Prices", "Prijzen")) { page = WebPage(RecupList.prices) }
                    Button("Instagram") { openURL(URL(string: RecupList.instagram)!) }
                    Button(t("About Recup", "Over Recup"), action: onAbout)
                }
                .buttonStyle(.bordered)
                Loaded(load: { try await RecupList.load(from: tonight) }) { days, contact in list(days, contact) }
            }
            .padding(20)
        }
        .background(Color.page)
        .navigationTitle("Recup").navigationBarTitleDisplayMode(.inline)
        .opens($page)
    }

    @ViewBuilder
    private func list(_ days: [RecupDay], _ contact: RecupContact) -> some View {
        if let party = days.first(where: { $0.date == tonight })?.party {
            VStack(alignment: .leading, spacing: 4) {
                Text(t("Tonight at Recup", "Vanavond in Recup")).font(.caption)
                Text(party).font(.title2.bold())
            }
            .foregroundStyle(.white).padding(16).frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.banner, in: RoundedRectangle(cornerRadius: 18))
        }
        let parties = days.filter { $0.party != nil && $0.date > tonight }.prefix(4)
        if !parties.isEmpty {
            SectionTitle(t("Coming up", "Binnenkort"))
            ForEach(parties) { Text("\($0.date.relative(to: model.today)): \($0.party ?? "")") }
        }
        SectionTitle(t("Free shifts", "Vrije shiften"))
        Text(t("Tap a shift to ask \(contact.name) for it. The app copies a message, which you paste in Messenger.",
               "Tik op een shift om die aan \(contact.name) te vragen. De app kopieert een bericht, dat je in Messenger plakt."))
        Picker(t("Kind of shift", "Soort shift"), selection: $role) {
            Text(t("All shifts", "Alle shiften")).tag(RecupRole?.none)
            ForEach(RecupRole.allCases, id: \.self) { Text($0.label).tag(RecupRole?.some($0)) }
        }
        .pickerStyle(.menu).buttonStyle(.bordered)
        let shown = days.compactMap { day -> RecupDay? in
            var day = day
            day.free = day.free.filter { role == nil || $0.role == role }
            return day.free.isEmpty ? nil : day
        }
        if shown.isEmpty {
            Text(t("No free shifts in the list right now.", "Er staan nu geen vrije shiften in de lijst.")).foregroundStyle(.secondary)
        }
        ForEach(shown) { card($0, contact) }
        Text(t("From Recup's own shift list. \(contact.name) decides who gets a shift.",
               "Uit de shiftenlijst van Recup. \(contact.name) beslist wie een shift krijgt.")).font(.footnote).foregroundStyle(.secondary)
    }

    private func card(_ day: RecupDay, _ contact: RecupContact) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(day.date.relative(to: model.today)).font(.headline)
                if let party = day.party { Text(party).font(.caption).foregroundStyle(Color.logoRed) }
            }
            ForEach(day.free, id: \.self) { shift in
                Button { ask(day, shift, contact) } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text([shift.role.label, shift.hours].compactMap { $0 }.joined(separator: ", "))
                            Text(shift.free == 1 ? t("1 place free", "1 plaats vrij") : t("\(shift.free) places free", "\(shift.free) plaatsen vrij"))
                                .font(.caption).foregroundStyle(.secondary)
                        }
                        Spacer()
                        Image(systemName: "paperplane.fill").foregroundStyle(Color.accentColor)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain).accessibilityHint(t("Asks \(contact.name)", "Vraagt het aan \(contact.name)"))
            }
        }
        .cardStyle()
    }

    private func ask(_ day: RecupDay, _ shift: RecupShift, _ contact: RecupContact) {
        let role = shift.role == .dj ? shift.role.label : shift.role.label.lowercased()
        let time = shift.hours.map { " (\($0))" } ?? ""
        UIPasteboard.general.string = t(
            "Hi \(contact.name)! Is the \(role) shift at Recup on \(day.date.long)\(time) still free? I'd like to do it.",
            "Hoi \(contact.name)! Is de shift als \(role) in Recup op \(day.date.long)\(time) nog vrij? Ik wil die graag doen.")
        openURL(URL(string: contact.url)!)
    }
}
