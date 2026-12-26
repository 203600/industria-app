import Foundation
import Observation

/// The student's Toledo data. It stays in memory, except for course files the student opens.
@MainActor
@Observable
final class ToledoModel {
    /// Nil until the student has logged in on this phone.
    private(set) var userId: String?
    private(set) var courses: [Course] = []
    private(set) var news: [Announcement] = []
    private(set) var calendar: [CalendarEntry] = []
    private(set) var loading = false
    /// The student was logged in before, but Toledo ended the session.
    private(set) var expired = false
    private(set) var failed = false
    /// It failed because Toledo itself has a problem.
    private(set) var down = false
    /// From Toledo's start page, which has its own login.
    private(set) var portal: Portal?
    /// The app should try to log in to the start page out of sight, see PortalImport. Once each time the app runs.
    private(set) var portalLogin = false
    private var triedPortalLogin = false

    private let demo: Bool
    private let api = Toledo(cookies: { await InAppWeb.cookieHeader(for: $0) })
    private let folder = URL.cachesDirectory.appending(path: "downloads")
    private var used: Bool {
        get { UserDefaults.standard.bool(forKey: "toledoUsed") }
        set { UserDefaults.standard.set(newValue, forKey: "toledoUsed") }
    }

    var signedIn: Bool { userId != nil }

    /// Without the announcements that `news` already has, with their text.
    var updates: [ToledoUpdate] {
        let titles = Set(news.map(\.title))
        return (portal?.updates ?? []).filter { $0.kind != .announcement || !titles.contains($0.title) }
    }

    /// The course that `update` is about, when Blackboard gave the courses.
    func course(of update: ToledoUpdate) -> Course? {
        courses.first { $0.code == update.courseCode } ?? courses.first { $0.name == update.course }
    }

    init(demo: Bool) {
        self.demo = demo
        guard demo else {
            // Course files are only kept while the app runs.
            try? FileManager.default.removeItem(at: folder)
            return
        }
        if ProcessInfo.processInfo.arguments.contains("-toledo-down") { (failed, down) = (true, true) }
        if !Set(ProcessInfo.processInfo.arguments).isDisjoint(with: ["-toledo", "-toledo-portal"]) {
            func update(_ id: String, _ title: String, _ kind: UpdateKind, _ hour: Int, _ course: String = "Example course A") -> ToledoUpdate {
                ToledoUpdate(id: id, title: title, course: course, courseCode: nil, kind: kind, posted: leuvenDate(2027, 2, 8, hour))
            }
            portal = Portal(
                courses: [Course(id: "A", name: "Example course A", code: "", community: false, lastOpened: nil),
                          Course(id: "B", name: "Example community", code: "", community: true, lastOpened: nil)],
                updates: [update("1", "New slides", .content, 16), update("2", "Lab report graded", .grade, 15), update("3", "Practice test", .test, 14),
                          update("4", "Party on Thursday", .announcement, 13, "Example community"), update("5", "Question about week 1", .message, 12),
                          update("6", "Reading list", .content, 11)],
                unreadMail: 3)
        }
        guard ProcessInfo.processInfo.arguments.contains("-toledo") else { return }
        userId = "demo"
        courses = [Course(id: "1", name: "Example course A", code: "A", community: false, lastOpened: nil),
                   Course(id: "2", name: "Example community", code: "B", community: true, lastOpened: nil)]
        news = [Announcement(id: "1", course: "Example course A", title: "Room change",
                             html: "<p>We meet in <i>03.14</i>.</p>", posted: leuvenDate(2027, 2, 8, 11))]
        let due = leuvenDate(2027, 2, 12, 23, 59)!
        calendar = [CalendarEntry(title: "Example report", start: due, end: due, location: "Example course A", source: .toledo)]
    }

    /// The last deadlines, kept only so that their reminders stay when the app opens without Toledo.
    static var savedDeadlines: [CalendarEntry] {
        get { UserDefaults.standard.data(forKey: "deadlines").flatMap { try? JSONDecoder().decode([CalendarEntry].self, from: $0) } ?? [] }
        set { UserDefaults.standard.set(try? JSONEncoder().encode(newValue), forKey: "deadlines") }
    }

    /// Loads Toledo when the student has logged in on this phone before.
    func resume() async {
        if used && !signedIn { await refresh() }
    }

    func refresh() async {
        guard !demo, !loading else { return }
        loading = true
        failed = false
        down = false
        async let start: Void = loadPortal()
        await loadBlackboard()
        await start
        loading = false
    }

    private func loadPortal() async {
        do {
            let portal = try await api.portal()
            used = true
            // What is on screen here needs no notification.
            ToledoNews.known = Set(portal.updates.map(\.id))
            self.portal = portal
            portalLogin = false
        } catch is NotSignedIn {
            portal = nil
            portalLogin = !triedPortalLogin
        } catch {
            // The last version stays.
        }
    }

    /// The app tried to log in to the start page.
    func portalLoginDone(_ worked: Bool) async {
        guard portalLogin else { return }
        triedPortalLogin = true
        portalLogin = false
        if worked { await loadPortal() }
    }

    private func loadBlackboard() async {
        do {
            let id = try await api.userId()
            used = true
            courses = try await api.courses(id)
            userId = id
            expired = false
            async let items = try? api.calendar(from: Date().addingTimeInterval(-86_400))
            let api = api
            let all = await withTaskGroup(of: [Announcement].self) { group in
                // One course that fails must not hide the others.
                for course in courses.prefix(8) { group.addTask { (try? await api.announcements(course, limit: 5)) ?? [] } }
                return await group.reduce(into: []) { $0 += $1 }
            }
            news = Array(all.sorted { ($0.posted ?? .distantPast) > ($1.posted ?? .distantPast) }.prefix(20))
            if let items = await items {
                calendar = items
                Self.savedDeadlines = items
            }
        } catch is NotSignedIn {
            clear()
            expired = used
        } catch {
            failed = true
            down = (error as? ToledoRefused)?.down == true
        }
    }

    func logOut() async {
        await InAppWeb.logOut(of: ["kuleuven.cloud", "kuleuven.be"])
        try? FileManager.default.removeItem(at: folder)
        used = false
        expired = false
        Self.savedDeadlines = []
        ToledoNews.known = nil
        portal = nil
        portalLogin = false
        triedPortalLogin = false
        clear()
    }

    private func clear() {
        userId = nil
        courses = []
        news = []
        calendar = []
    }

    // MARK: One course

    func contents(_ course: Course, _ folder: ContentItem?) async throws -> [ContentItem] {
        guard !demo else {
            if folder != nil { return [ContentItem(id: "4", title: "Week 1", html: "<p>Read this first.</p>", kind: .document, url: nil)] }
            return [ContentItem(id: "1", title: "Slides", html: "", kind: .folder, url: nil),
                    ContentItem(id: "2", title: "Practical information", html: "<p>Bring your <b>lab coat</b>. <a href='https://example.org'>Safety rules</a></p>", kind: .document, url: nil),
                    ContentItem(id: "3", title: "Quiz 1", html: "", kind: .task, url: nil)]
        }
        return try await api.contents(course.id, folder: folder?.id)
    }

    func attachments(_ course: Course, _ item: ContentItem) async throws -> [Attachment] {
        demo ? [Attachment(id: "9", name: "example.pdf")] : try await api.attachments(course.id, item.id)
    }

    func announcements(_ course: Course) async throws -> [Announcement] {
        demo ? news : try await api.announcements(course)
    }

    func grades(_ course: Course) async throws -> [Grade] {
        guard !demo else {
            return [Grade(id: "1", title: "Lab report", score: "14.5 / 20", due: nil), Grade(id: "2", title: "Exam", score: nil, due: nil)]
        }
        guard let userId else { throw NotSignedIn() }
        return try await api.grades(course.id, userId)
    }

    func download(_ url: URL, name: String? = nil) async throws -> URL {
        try await api.download(url, to: folder, name: name)
    }

    func download(_ file: Attachment, _ course: Course, _ item: ContentItem) async throws -> URL {
        guard let url = api.attachmentURL(course.id, item.id, file.id) else { throw Web.Failure() }
        return try await download(url, name: file.name)
    }
}
