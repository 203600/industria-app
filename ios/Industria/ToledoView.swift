import QuickLook
import SwiftUI

/// The screens inside the Toledo tab.
enum ToledoRoute: Hashable {
    case course(Course)
    case folder(Course, ContentItem)
    case alma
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
        .alert("Couldn't download this file", isPresented: $problem) { Button("OK", role: .cancel) {} }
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
                Tile(label: "Alma menu", icon: "fork.knife") { path.append(.alma) }
                Tile(label: "Mail", icon: "envelope.fill") { openMail($page) }
                Tile(label: "KU Loket", icon: "person.text.rectangle.fill") { page = WebPage(Links.kuLoket) }
            }
            if toledo.signedIn {
                if toledo.failed { Text("Couldn't refresh Toledo. Pull down to try again.").foregroundStyle(.secondary) }
                SectionTitle("Deadlines")
                if deadlines.isEmpty { Text("Nothing due in the coming weeks.").foregroundStyle(.secondary) }
                ForEach(Array(deadlines.enumerated()), id: \.element.id) { index, entry in
                    if index == 0 || entry.start.daysAfter(deadlines[index - 1].start) != 0 {
                        Text(entry.start.relative(to: model.today)).font(.subheadline).foregroundStyle(.secondary)
                    }
                    DayRow(item: .entry(entry), day: entry.start)
                }
                SectionTitle("Courses")
                if toledo.courses.count > 6 {
                    TextField("Search courses", text: $query).textFieldStyle(.roundedBorder).autocorrectionDisabled()
                }
                if courses.isEmpty && !toledo.loading { Text("No courses found.").foregroundStyle(.secondary) }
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
                    SectionTitle("Announcements")
                    ForEach(toledo.news, id: \.self) { AnnouncementCard(announcement: $0, showCourse: true) }
                }
            }
            SectionTitle("Class timetable")
            TimetableCard()
            if toledo.signedIn { Button("Log out of Toledo") { Task { await toledo.logOut() } }.padding(.top, 8) }
        }
        .refreshable { await toledo.refresh() }
    }

    private var loginCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(toledo.expired ? "Log in to Toledo again" : "Log in to Toledo").font(.headline)
            Text(toledo.failed ? "Couldn't reach Toledo. Check your connection and try again."
                 : "See your courses, files, announcements, grades and deadlines here. You log in on KU Leuven's own page.")
            Button { page = WebPage(Toledo.login) } label: {
                Group {
                    if toledo.loading { ProgressView() } else { Text("Log in with KU Leuven") }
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
                Text(model.hasTimetable ? "In your agenda" : loading ? "Loading from KU Loket…" : "Not in your agenda yet").font(.headline)
                Spacer()
                if model.hasTimetable { Button("Remove", role: .destructive) { model.disconnect(.timetable) } }
                if loading { ProgressView() }
            }
            if !model.hasTimetable && !loading {
                if model.timetableImport == .noLink {
                    Text("KU Loket has no calendar for you yet. Turn on Agenda Sync there, then close the page.")
                    main("Turn on in KU Loket", KuLoket.agendaSync)
                } else {
                    if model.timetableImport == .failed { Text("KU Loket needs you to log in once more.") }
                    main("Load my timetable", KuLoket.feed)
                }
                Button(open ? "Close" : "Use a calendar link instead") { withAnimation { open.toggle() } }
            }
            if open && !model.hasTimetable {
                TextField("Calendar link", text: $link).textFieldStyle(.roundedBorder)
                    .keyboardType(.URL).textInputAutocapitalization(.never).autocorrectionDisabled()
                Text("The link stays on this phone. Anyone who has it can read your timetable, so don't share it.")
                    .font(.caption).foregroundStyle(.secondary)
                Button("Save link") {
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
