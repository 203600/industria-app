import SwiftUI

extension Color {
    static let recup = Color(hex: 0xE0DE4C)
}

private struct Slanted: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: .zero)
            path.addLine(to: CGPoint(x: rect.maxX, y: 0))
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
            path.addLine(to: CGPoint(x: 0, y: rect.maxY * 0.8))
        }
    }
}

private func photoURL(_ name: String) -> URL? { URL(string: "https://fakbarrecup.be/images/2022/07/15/\(name)") }

private func photo(_ name: String) -> some View {
    Color(hex: 0x171717)
        .overlay { AsyncImage(url: photoURL(name)) { $0.resizable().scaledToFill() } placeholder: { Color.clear } }
        .clipped().accessibilityHidden(true)
}

/// A black and white photo of the crowd, from Recup's site.
struct RecupCrowd: View {
    var body: some View { photo("284769126_1703371296684055_8713728246592129440_n.jpg").grayscale(1).opacity(0.55) }
}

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
            LazyVStack(alignment: .leading, spacing: 12) {
                header
                HStack(spacing: 12) {
                    tile("drank-2.jpg", t("Price list", "Prijslijst", "Liste des prix"), t("Our prices", "Onze prijzen", "Nos prix")) { page = WebPage(RecupList.prices) }
                    tile("rood-2.jpg", t("The bar", "De fakbar", "Le bar"), t("About Recup", "Over Recup", "À propos de Recup"), action: onAbout)
                }
                .padding(.horizontal, 20)
                Button("Instagram @fakbar_recup") { openURL(URL(string: RecupList.instagram)!) }.padding(.horizontal, 20)
                Loaded(load: { try await RecupList.load(from: tonight) }) { days, contact in list(days, contact) }
                    .padding(.horizontal, 20)
            }
            .padding(.bottom, 24)
        }
        // The look of fakbarrecup.be: black with yellow, in light and in dark mode.
        .background(Color.black).tint(.recup).environment(\.colorScheme, .dark)
        .navigationTitle("Recup").navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.black, for: .navigationBar, .tabBar).toolbarBackground(.visible, for: .navigationBar, .tabBar)
        .toolbarColorScheme(.dark, for: .navigationBar, .tabBar)
        .onAppear { model.blackPage = true }
        .onDisappear { model.blackPage = false }
        .opens($page)
    }

    /// Recup's logo over a photo of the crowd, with the slanted edge of their site. Both come from there.
    private var header: some View {
        RecupCrowd()
            .frame(height: 200).clipShape(Slanted())
            .overlay {
                AsyncImage(url: photoURL("cupppie.png")) { image in
                    image.resizable().scaledToFit()
                } placeholder: {
                    Text("Recup").font(.system(size: 48, design: .serif)).foregroundStyle(.white)
                }
                .padding(.horizontal, 36).accessibilityHidden(true)
            }
    }

    /// A darkened photo with a yellow button that has the double edge of Recup's site.
    private func tile(_ name: String, _ title: String, _ button: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 8) {
                Spacer(minLength: 0)
                Text(title.uppercased()).font(.headline).foregroundStyle(.white)
                Text(button).font(.subheadline.weight(.medium)).foregroundStyle(.black)
                    .padding(.horizontal, 14).padding(.vertical, 6).background(Color.recup)
                    .padding(.vertical, 4).border(Color.recup)
            }
            .padding(.vertical, 16).frame(maxWidth: .infinity, minHeight: 170)
            .background { photo(name).opacity(0.6) }
            .clipShape(RoundedRectangle(cornerRadius: 6)).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private func heading(_ text: String) -> some View {
        Text(text).font(.system(.title, design: .serif).bold()).foregroundStyle(.white).padding(.top, 14).accessibilityAddTraits(.isHeader)
    }

    private func list(_ days: [RecupDay], _ contact: RecupContact) -> some View {
        let parties = days.filter { $0.party != nil && $0.date > tonight }.prefix(4)
        let shown = days.compactMap { day -> RecupDay? in
            var day = day
            day.free = day.free.filter { role == nil || $0.role == role }
            return day.free.isEmpty ? nil : day
        }
        return LazyVStack(alignment: .leading, spacing: 12) {
            if let party = days.first(where: { $0.date == tonight })?.party {
                VStack(alignment: .leading, spacing: 4) {
                    Text(t("Tonight at Recup", "Vanavond in Recup", "Ce soir au Recup"))
                    Text(party).font(.system(.title, design: .serif).bold())
                }
                .foregroundStyle(.black).padding(16).frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.recup).padding(6).border(Color.recup, width: 2)
            }
            if !parties.isEmpty {
                heading(t("Coming up", "Binnenkort", "Bientôt"))
                ForEach(parties) { day in
                    HStack(spacing: 14) {
                        Text(day.date.short).foregroundStyle(Color.recup).frame(minWidth: 92, alignment: .leading)
                        Text(day.party ?? "").bold().foregroundStyle(.white)
                    }
                    .accessibilityElement(children: .combine)
                }
            }
            heading(t("Free shifts", "Vrije shiften", "Shifts libres"))
            Text(t("Tap a shift to ask \(contact.name) for it. The app copies a message, which you paste in Messenger.",
                   "Tik op een shift om die aan \(contact.name) te vragen. De app kopieert een bericht, dat je in Messenger plakt.",
                   "Touche un shift pour le demander à \(contact.name). L'appli copie un message, que tu colles dans Messenger."))
                .foregroundStyle(.secondary)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    chip(t("All", "Alles", "Tout"), nil)
                    ForEach(RecupRole.allCases, id: \.self) { chip($0.label, $0) }
                }
            }
            if shown.isEmpty {
                Text(t("No free shifts in the list right now.", "Er staan nu geen vrije shiften in de lijst.", "Aucun shift libre dans la liste pour le moment.")).foregroundStyle(.secondary)
            }
            ForEach(shown) { card($0, contact) }
            Text(t("From Recup's own shift list. \(contact.name) decides who gets a shift.",
                   "Uit de shiftenlijst van Recup. \(contact.name) beslist wie een shift krijgt.",
                   "D'après la liste de shifts de Recup. \(contact.name) décide qui reçoit un shift.")).font(.footnote).foregroundStyle(.secondary)
        }
    }

    private func chip(_ label: String, _ value: RecupRole?) -> some View {
        let chosen = role == value
        return Button(label) { role = value }
            .font(.subheadline.weight(.medium)).foregroundStyle(chosen ? .black : .white)
            .padding(.horizontal, 14).padding(.vertical, 8)
            .background(chosen ? Color.recup : .clear, in: RoundedRectangle(cornerRadius: 6))
            .overlay { RoundedRectangle(cornerRadius: 6).strokeBorder(chosen ? Color.recup : .gray) }
            .buttonStyle(.plain).accessibilityAddTraits(chosen ? .isSelected : [])
    }

    private func card(_ day: RecupDay, _ contact: RecupContact) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 2) {
                Text(day.date.relative(to: model.today)).font(.system(.title3, design: .serif).bold()).foregroundStyle(.white)
                if let party = day.party { Text(party).font(.subheadline.weight(.medium)).foregroundStyle(Color.recup) }
            }
            ForEach(day.free, id: \.self) { shift in
                Button { ask(day, shift, contact) } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text([shift.role.label, shift.hours].compactMap { $0 }.joined(separator: ", ")).foregroundStyle(.white)
                            Text(shift.free == 1 ? t("1 place free", "1 plaats vrij", "1 place libre") : t("\(shift.free) places free", "\(shift.free) plaatsen vrij", "\(shift.free) places libres"))
                                .font(.caption).foregroundStyle(.secondary)
                        }
                        Spacer()
                        Image(systemName: "paperplane.fill").foregroundStyle(Color.recup)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain).accessibilityHint(t("Asks \(contact.name)", "Vraagt het aan \(contact.name)", "Demande à \(contact.name)"))
            }
        }
        .padding(16).frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(hex: 0x171717), in: RoundedRectangle(cornerRadius: 6))
    }

    private func ask(_ day: RecupDay, _ shift: RecupShift, _ contact: RecupContact) {
        let role = shift.role == .dj ? shift.role.label : shift.role.label.lowercased()
        let time = shift.hours.map { " (\($0))" } ?? ""
        UIPasteboard.general.string = t(
            "Hi \(contact.name)! Is the \(role) shift at Recup on \(day.date.long)\(time) still free? I'd like to do it.",
            "Hoi \(contact.name)! Is de shift als \(role) in Recup op \(day.date.long)\(time) nog vrij? Ik wil die graag doen.",
            "Salut \(contact.name) ! Le shift (\(role)) au Recup le \(day.date.long)\(time) est-il encore libre ? J'aimerais le faire.")
        openURL(URL(string: contact.url)!)
    }
}
