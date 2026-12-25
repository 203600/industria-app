import QuickLook
import SwiftUI

/// The screens inside the Toledo tab.
enum ToledoRoute: Hashable {
    case course(Course)
    case folder(Course, ContentItem)
    case alma, libraries, room
}

struct ToledoView: View {
    @Environment(AppModel.self) private var model
    @Binding var path: [ToledoRoute]
    @State private var page: WebPage?
    @State private var file: URL?
    @State private var problem = false
    @State private var query = ""

    private var toledo: ToledoModel { model.toledo }

    var body: some View {
        NavigationStack(path: $path) {
            overview
                .toolbar(.hidden, for: .navigationBar)
                .navigationDestination(for: ToledoRoute.self) { route in
                    switch route {
                    case .course(let course): CourseView(course: course, page: $page)
                    case .folder(let course, let folder):
                        ContentList(course: course, folder: folder, page: $page)
                            .navigationTitle(folder.title).navigationBarTitleDisplayMode(.inline)
                    case .alma: AlmaView()
                    case .libraries: LibrariesView()
                    case .room: RoomView()
                    }
                }
        }
        // Links in a teacher's text: a Toledo file is downloaded, a web page opens in the app.
        .environment(\.openURL, OpenURLAction { url in
            if Toledo.isFile(url) {
                Task { do { file = try await toledo.download(url) } catch { problem = true } }
                return .handled
            }
            guard url.scheme == "https" || url.scheme == "http" else { return .systemAction }
            page = WebPage(url: url)
            return .handled
        })
        .quickLookPreview($file)
        .alert(t("Couldn't download this file", "Kon dit bestand niet downloaden"), isPresented: $problem) { Button("OK", role: .cancel) {} }
        .opens($page)
    }

    private var overview: some View {
        let deadlines = Array(toledo.calendar.filter { $0.end > model.now }.prefix(5))
        let words = query.trimmingCharacters(in: .whitespaces)
        let courses = toledo.courses.filter {
            words.isEmpty || $0.name.localizedCaseInsensitiveContains(words) || $0.code.localizedCaseInsensitiveContains(words)
        }
        return Page(title: "Toledo", subtitle: "") {
            if !toledo.signedIn { loginCard }
            HStack(spacing: 10) {
                Tile(label: t("Alma menu", "Alma-menu"), icon: "fork.knife") { path.append(.alma) }
                Tile(label: "Mail", icon: "envelope.fill") { openMail($page) }
                Tile(label: "KU Loket", icon: "person.text.rectangle.fill") { page = WebPage(Links.kuLoket) }
            }
            HStack(spacing: 10) {
                Tile(label: t("Libraries", "Bibliotheken"), icon: "books.vertical.fill") { path.append(.libraries) }
                Tile(label: t("Find a room", "Zoek een lokaal"), icon: "mappin.and.ellipse") { path.append(.room) }
            }
            if toledo.signedIn {
                if toledo.failed { Text(t("Couldn't refresh Toledo. Pull down to try again.", "Kon Toledo niet vernieuwen. Trek omlaag om opnieuw te proberen.")).foregroundStyle(.secondary) }
                SectionTitle("Deadlines")
                if deadlines.isEmpty { Text(t("Nothing due in the coming weeks.", "De komende weken hoef je niets in te dienen.")).foregroundStyle(.secondary) }
                ForEach(Array(deadlines.enumerated()), id: \.element.id) { index, entry in
                    if index == 0 || entry.start.daysAfter(deadlines[index - 1].start) != 0 {
                        Text(entry.start.relative(to: model.today)).font(.subheadline).foregroundStyle(.secondary)
                    }
                    DayRow(item: .entry(entry), day: entry.start)
                }
                SectionTitle(t("Courses", "Vakken"))
                if toledo.courses.count > 6 {
                    TextField(t("Search courses", "Zoek vakken"), text: $query).textFieldStyle(.roundedBorder).autocorrectionDisabled()
                }
                if courses.isEmpty && !toledo.loading { Text(t("No courses found.", "Geen vakken gevonden.")).foregroundStyle(.secondary) }
                ForEach(courses) { course in
                    Button { path.append(.course(course)) } label: {
                        Label(course.name, systemImage: course.community ? "person.3.fill" : "book.fill")
                            .font(.headline).multilineTextAlignment(.leading).foregroundStyle(.white)
                            .padding(16).frame(maxWidth: .infinity, alignment: .leading)
                            .background(model.courseColors[course.name] ?? .navyBright, in: RoundedRectangle(cornerRadius: 18))
                    }
                    .buttonStyle(.plain)
                }
                if !toledo.news.isEmpty {
                    SectionTitle(t("Announcements", "Aankondigingen"))
                    ForEach(toledo.news, id: \.self) { AnnouncementCard(announcement: $0, showCourse: true) }
                }
            }
            SectionTitle(t("Class timetable", "Lessenrooster"))
            TimetableCard()
            if toledo.signedIn { Button(t("Log out of Toledo", "Uitloggen bij Toledo")) { Task { await toledo.logOut() } }.padding(.top, 8) }
        }
        .refreshable { await toledo.refresh() }
    }

    private var loginCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(toledo.expired ? t("Log in to Toledo again", "Log opnieuw in bij Toledo") : t("Log in to Toledo", "Log in bij Toledo")).font(.headline)
            Text(toledo.failed ? t("Couldn't reach Toledo. Check your connection and try again.", "Kon Toledo niet bereiken. Controleer je verbinding en probeer opnieuw.")
                 : t("See your courses, files, announcements, grades and deadlines here. You log in on KU Leuven's own page.", "Zie hier je vakken, bestanden, aankondigingen, punten en deadlines. Je logt in op de pagina van KU Leuven zelf."))
            Button { page = WebPage(Toledo.login) } label: {
                Group {
                    if toledo.loading { ProgressView() } else { Text(t("Log in with KU Leuven", "Inloggen met KU Leuven")) }
                }
                .frame(maxWidth: .infinity).foregroundStyle(Color(.systemBackground))
            }
            .buttonStyle(.borderedProminent).controlSize(.large).disabled(toledo.loading)
        }
        .cardStyle()
    }
}

/// Opens the Outlook app, or the student mail website when it isn't installed.
@MainActor
func openMail(_ page: Binding<WebPage?>) {
    UIApplication.shared.open(URL(string: "ms-outlook://")!) { opened in
        if !opened { page.wrappedValue = WebPage(Links.mail) }
    }
}

struct AnnouncementCard: View {
    @Environment(AppModel.self) private var model
    let announcement: Announcement
    let showCourse: Bool
    @State private var open = false

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Button { withAnimation { open.toggle() } } label: {
                VStack(alignment: .leading, spacing: 4) {
                    Text(announcement.title).font(.headline).multilineTextAlignment(.leading)
                    Text([showCourse ? announcement.course : nil, announcement.posted?.short].compactMap { $0 }.joined(separator: " · "))
                        .font(.caption).foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity, alignment: .leading).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            if open { Text(teacherText(announcement.html)).padding(.top, 8) }
        }
        .cardStyle()
        .overlay(alignment: .leading) {
            if showCourse, let color = model.courseColors[announcement.course] {
                Capsule().fill(color).frame(width: 5).padding(.vertical, 12)
            }
        }
    }
}

private struct TimetableCard: View {
    @Environment(AppModel.self) private var model
    @State private var open = false
    @State private var link = ""
    @State private var page: WebPage?

    private var loading: Bool { !model.hasTimetable && (model.timetableImport == .loading || model.connecting == .timetable) }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(model.hasTimetable ? t("In your agenda", "In je agenda") : loading ? t("Loading from KU Loket…", "Laden uit KU Loket…") : t("Not in your agenda yet", "Nog niet in je agenda")).font(.headline)
                Spacer()
                if model.hasTimetable { Button(t("Remove", "Verwijderen"), role: .destructive) { model.disconnect(.timetable) } }
                if loading { ProgressView() }
            }
            if !model.hasTimetable && !loading {
                if model.timetableImport == .noLink {
                    Text(t("KU Loket has no calendar for you yet. Turn on Agenda Sync there, then close the page.", "KU Loket heeft nog geen agenda voor jou. Zet daar Agenda Sync aan en sluit dan de pagina."))
                    main(t("Turn on in KU Loket", "Aanzetten in KU Loket"), KuLoket.agendaSync)
                } else {
                    if model.timetableImport == .failed { Text(t("KU Loket needs you to log in once more.", "Je moet nog eens inloggen bij KU Loket.")) }
                    main(t("Load my timetable", "Mijn lessenrooster laden"), KuLoket.feed)
                }
                Button(open ? t("Close", "Sluiten") : t("Use a calendar link instead", "Gebruik een agendalink")) { withAnimation { open.toggle() } }
            }
            if open && !model.hasTimetable {
                TextField(t("Calendar link", "Agendalink"), text: $link).textFieldStyle(.roundedBorder)
                    .keyboardType(.URL).textInputAutocapitalization(.never).autocorrectionDisabled()
                Text(t("The link stays on this phone. Anyone who has it can read your timetable, so don't share it.", "De link blijft op deze telefoon. Wie de link heeft, kan je rooster lezen, dus deel hem niet."))
                    .font(.caption).foregroundStyle(.secondary)
                Button(t("Save link", "Link bewaren")) {
                    Task {
                        await model.connect(.timetable, link)
                        if model.hasTimetable { link = ""; open = false }
                    }
                }
                .buttonStyle(.bordered).disabled(link.isEmpty || loading)
            }
        }
        .cardStyle()
        .opens($page)
    }

    private func main(_ label: String, _ link: String) -> some View {
        Button { page = WebPage(link) } label: {
            Text(label).frame(maxWidth: .infinity).foregroundStyle(Color(.systemBackground))
        }
        .buttonStyle(.borderedProminent).controlSize(.large)
    }
}
