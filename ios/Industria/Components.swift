import SafariServices
import SwiftUI

extension Color {
    static let navy = Color(red: 9 / 255, green: 32 / 255, blue: 89 / 255)
    static let navyBright = Color(red: 39 / 255, green: 71 / 255, blue: 168 / 255)
    /// The red of the logo, a little brighter so that it also stands out on black.
    static let logoRed = Color(hex: 0xD23850)
    static let personal = Color(hex: 0x9333EA)
    /// The background of banners: Industria's blue, or grey in dark mode.
    static let banner = Color(UIColor { UIColor($0.userInterfaceStyle == .dark ? Color(hex: 0x1C1C1C) : .navy) })
    static let bannerBright = Color(UIColor { UIColor($0.userInterfaceStyle == .dark ? Color(hex: 0x3A3A3A) : .navyBright) })
    static let card = Color(.secondarySystemGroupedBackground)
    static let page = Color(.systemGroupedBackground)
}

/// A web page to show over the current screen.
struct WebPage: Identifiable {
    let url: URL
    var id: URL { url }
    init(_ link: String) { url = URL(string: link)! }
    init(url: URL) { self.url = url }
}

private struct SafariView: UIViewControllerRepresentable {
    let url: URL
    func makeUIViewController(context: Context) -> SFSafariViewController { SFSafariViewController(url: url) }
    func updateUIViewController(_ controller: SFSafariViewController, context: Context) {}
}

/// Shows Industria and KU Leuven pages with the app's login, and every other page in Safari's view.
private struct PageOpener: ViewModifier {
    @Environment(AppModel.self) private var model
    @Binding var page: WebPage?
    @State private var visited: URL?

    func body(content: Content) -> some View {
        content
            .fullScreenCover(item: $page, onDismiss: {
                guard let page = visited else { return }
                let host = page.host ?? ""
                visited = nil
                if host.hasSuffix("industria.be") { Task { await model.accountPageClosed() } }
                if page.absoluteString == KuLoket.agendaSync { model.importTimetable() }
                if host.contains("kuleuven") { Task { await model.toledo.refresh() } }
            }) { page in
                if InAppWeb.handles(page.url) {
                    InAppWeb(url: page.url).onAppear { visited = page.url }
                } else {
                    SafariView(url: page.url).ignoresSafeArea()
                }
            }
    }
}

extension View {
    func opens(_ page: Binding<WebPage?>) -> some View {
        modifier(PageOpener(page: page))
    }

    func cardStyle() -> some View {
        padding(16).frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.card, in: RoundedRectangle(cornerRadius: 18))
    }
}

/// Scrolling page with a title, shared by most tabs.
struct Page<Content: View>: View {
    let title: String
    let subtitle: String
    var logo = false
    /// Buttons next to the title.
    var corner = AnyView(EmptyView())
    @ViewBuilder let content: Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                PageTitle(title: title, subtitle: subtitle, logo: logo)
                    .frame(maxWidth: .infinity, alignment: .leading).overlay(alignment: .trailing) { corner }
                content
            }
            .padding(.horizontal, 20).padding(.bottom, 24)
        }
        .background(Color.page)
    }
}

struct PageTitle: View {
    let title: String
    var subtitle = ""
    var logo = false

    var body: some View {
        HStack(spacing: 14) {
            if logo {
                // The logo has dark outlines, so it always sits on white.
                Image("Mark").resizable().scaledToFit().padding(7).frame(width: 56, height: 56)
                    .background(.white, in: Circle()).accessibilityHidden(true)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.largeTitle.bold()).accessibilityAddTraits(.isHeader)
                if !subtitle.isEmpty { Text(subtitle).foregroundStyle(.secondary) }
            }
        }
        .padding(.top, 12)
    }
}

struct SectionTitle: View {
    let text: String
    init(_ text: String) { self.text = text }
    var body: some View { Text(text).font(.title2.bold()).padding(.top, 10).accessibilityAddTraits(.isHeader) }
}

/// The activity's banner, over a gradient that stays visible while loading or offline.
struct EventImage: View {
    let event: IndustriaEvent
    var body: some View {
        LinearGradient(colors: [.bannerBright, .banner], startPoint: .topLeading, endPoint: .bottomTrailing)
            .overlay {
                if let url = event.imageURL {
                    AsyncImage(url: url) { $0.resizable().scaledToFill() } placeholder: { Color.clear }
                }
            }
            .clipped().accessibilityHidden(true)
    }
}

struct SignedUpPill: View {
    @Environment(AppModel.self) private var model
    let event: IndustriaEvent

    var body: some View {
        if model.signUps?.contains(event.id) == true {
            Label(t("You're signed up", "Je bent ingeschreven", "Tu es inscrit"), systemImage: "checkmark.circle.fill")
                .font(.caption.weight(.medium)).padding(.horizontal, 10).padding(.vertical, 5)
                .foregroundStyle(.white).background(Color.logoRed, in: Capsule())
        }
    }
}

/// Says whether the student has class during the event. Shows nothing until a timetable is connected.
struct ClashPill: View {
    @Environment(AppModel.self) private var model
    let event: IndustriaEvent

    var body: some View {
        if model.hasTimetable {
            let classes = clashes(event, model.calendar)
            let free = classes.isEmpty
            let text = free ? t("No class then", "Dan geen les", "Sans cours") : classes.count == 1 ? t("Class: \(classes[0].title)", "Les: \(classes[0].title)", "Cours : \(classes[0].title)") : t("Overlaps \(classes.count) classes", "Overlapt met \(classes.count) lessen", "Chevauche \(classes.count) cours")
            Label(text, systemImage: free ? "checkmark.circle.fill" : "exclamationmark.triangle.fill")
                .font(.caption.weight(.medium)).lineLimit(1)
                .padding(.horizontal, 10).padding(.vertical, 5)
                .foregroundStyle(.white)
                .background(free ? Color.navyBright : .logoRed, in: Capsule())
        }
    }
}

struct DayRow: View {
    @Environment(AppModel.self) private var model
    let item: DayItem
    let day: Date

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            VStack(alignment: .leading) {
                if allDay {
                    Text(t("All day", "Hele dag", "Toute la journée")).font(.subheadline.weight(.semibold))
                } else {
                    Text(item.start.clock).font(.headline)
                    if let end { Text(end.clock).font(.caption).foregroundStyle(.secondary) }
                }
            }
            .frame(minWidth: 54, alignment: .leading)
            Capsule().fill(accent).frame(width: 4)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.body.weight(.semibold))
                Text([kind, place].compactMap { $0 }.joined(separator: " · ")).font(.caption).foregroundStyle(.secondary)
            }
        }
        .fixedSize(horizontal: false, vertical: true)
        .padding(16).frame(maxWidth: .infinity, alignment: .leading)
        .background(tinted ? accent.opacity(0.13) : .clear)
        .background(Color.card).clipShape(RoundedRectangle(cornerRadius: 18))
        .accessibilityElement(children: .combine)
    }

    private var tinted: Bool {
        if case .activity = item { return false } else { return true }
    }

    private var startsEarlier: Bool { item.start.daysAfter(day) < 0 }

    private var allDay: Bool {
        if case .entry(let entry) = item, entry.allDay { return true }
        if case .personal(let own) = item, own.allDay { return true }
        if case .exam(let exam) = item, exam.allDay { return true }
        return startsEarlier
    }

    private var title: String {
        switch item {
        case .activity(let event): return event.title
        case .entry(let entry): return entry.title
        case .personal(let own): return own.title
        case .shift(let shift): return shift.title
        case .exam(let exam): return exam.title
        }
    }

    private var place: String? {
        switch item {
        case .activity(let event): return event.location
        case .entry(let entry): return entry.location
        case .personal(let own): return own.location
        case .shift(let shift): return shift.location
        case .exam(let exam): return exam.location
        }
    }

    private var end: Date? {
        switch item {
        case .activity(let event): return event.end
        case .entry(let entry): return entry.end > entry.start ? entry.end : nil
        case .personal(let own): return own.end > own.start ? own.end : nil
        case .shift(let shift): return shift.end
        case .exam(let exam): return exam.end
        }
    }

    private var kind: String {
        switch item {
        case .activity: return "Industria"
        case .entry(let entry):
            switch entry.source {
            case .timetable: return t("Class", "Les", "Cours")
            case .toledo: return "Toledo"
            case .phone: return t("Phone calendar", "Telefoonagenda", "Agenda du téléphone")
            }
        case .personal(let own): return own.weekly ? t("Personal, every week", "Persoonlijk, elke week", "Personnel, chaque semaine") : t("Personal", "Persoonlijk", "Personnel")
        case .shift: return t("Your shift", "Jouw shift", "Ton shift")
        case .exam(let exam): return [t("Exam", "Examen", "Examen"), exam.note].compactMap { $0 }.joined(separator: ", ")
        }
    }

    private var accent: Color {
        switch item {
        case .activity, .shift: return .logoRed
        case .personal: return .personal
        case .exam: return .exam
        case .entry(let entry):
            if entry.source == .phone { return .personal }
            let colors = model.courseColors
            return colors[entry.title] ?? colors[entry.location] ?? (entry.source == .timetable ? .accentColor : .gray)
        }
    }
}

/// A day's items, where tapping an activity or the student's own item opens it.
struct DayList: View {
    let items: [DayItem]
    let day: Date
    let onEvent: (IndustriaEvent) -> Void
    @State private var editing: PersonalItem?
    @Environment(AppModel.self) private var model

    var body: some View {
        ForEach(items) { item in
            switch item {
            case .activity(let event):
                Button { onEvent(event) } label: { DayRow(item: item, day: day) }.buttonStyle(.plain)
            case .personal(let own):
                // A repeated item is changed from its first day.
                Button { editing = model.personal.first { $0.id == own.id } } label: { DayRow(item: item, day: day) }.buttonStyle(.plain)
                    .sheet(item: $editing) { PersonalItemEditor(item: $0) }
            case .exam(let exam):
                if let own = model.personal.first(where: { $0.id == exam.personalId }) {
                    Button { editing = own } label: { DayRow(item: item, day: day) }.buttonStyle(.plain)
                        .sheet(item: $editing) { PersonalItemEditor(item: $0) }
                } else {
                    DayRow(item: item, day: day)
                }
            case .shift:
                LinkedRow(item: item, day: day, link: Links.myShifts)
            case .entry(let entry):
                if let room = entry.location.flatMap(Rooms.page) {
                    LinkedRow(item: item, day: day, link: room)
                } else {
                    DayRow(item: item, day: day)
                }
            }
        }
    }
}

/// A shift that opens the student's shifts on Industria's site, or a class that opens its room in the campus guide.
private struct LinkedRow: View {
    let item: DayItem
    let day: Date
    let link: String
    @State private var page: WebPage?

    var body: some View {
        Button { page = WebPage(link) } label: { DayRow(item: item, day: day) }.buttonStyle(.plain).opens($page)
    }
}

struct Tile: View {
    let label: String
    let icon: String
    /// A number on the icon, such as unread mail.
    var badge = 0
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 8) {
                Image(systemName: icon).font(.title2).frame(height: 28).foregroundStyle(Color.accentColor)
                    .overlay(alignment: .topTrailing) {
                        if badge > 0 {
                            Text(badge > 99 ? "99+" : "\(badge)").font(.caption2.bold()).foregroundStyle(.white).fixedSize()
                                .padding(.horizontal, 5).padding(.vertical, 1).background(Color.logoRed, in: Capsule())
                                .offset(x: 12, y: -6).accessibilityLabel(t("\(badge) unread", "\(badge) ongelezen", "\(badge) non lus"))
                        }
                    }
                Text(label).font(.footnote.weight(.medium)).lineLimit(1).minimumScaleFactor(0.7)
            }
            .frame(maxWidth: .infinity).padding(.vertical, 14).padding(.horizontal, 4)
            .background(Color.card, in: RoundedRectangle(cornerRadius: 18))
        }
        .buttonStyle(.plain)
    }
}
