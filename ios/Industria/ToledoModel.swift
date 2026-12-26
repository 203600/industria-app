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
    /// From Toledo's start page, only while `down`.
    private(set) var portal: Portal?

    private let demo: Bool
    private let api = Toledo(cookies: { await InAppWeb.cookieHeader(for: $0) })
    private let folder = URL.cachesDirectory.appending(path: "downloads")
    private var used: Bool {
        get { UserDefaults.standard.bool(forKey: "toledoUsed") }
        set { UserDefaults.standard.set(newValue, forKey: "toledoUsed") }
    }

    var signedIn: Bool { userId != nil }

    init(demo: Bool) {
        self.demo = demo
        guard demo else {
            // Course files are only kept while the app runs.
            try? FileManager.default.removeItem(at: folder)
            return
        }
        if ProcessInfo.processInfo.arguments.contains("-toledo-down") { (failed, down) = (true, true) }
        if ProcessInfo.processInfo.arguments.contains("-toledo-portal") {
            portal = Portal(
                courses: [Course(id: "A", name: "Example course A", code: "", community: false, lastOpened: nil),
                          Course(id: "B", name: "Example community", code: "", community: true, lastOpened: nil)],
                updates: [Announcement(id: "1", course: "Example course A", title: "New slides", html: "", posted: leuvenDate(2027, 2, 8, 11))])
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
        defer { loading = false }
        do {
            let id = try await api.userId()
            used = true
            courses = try await api.courses(id)
            userId = id
            portal = nil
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
            let blackboardDown = (error as? ToledoRefused)?.down == true
            portal = nil
            if blackboardDown { portal = try? await api.portal() }
            if portal != nil { used = true }
            failed = true
            down = blackboardDown
        }
    }

    func logOut() async {
        await InAppWeb.logOut(of: ["kuleuven.cloud", "kuleuven.be"])
        try? FileManager.default.removeItem(at: folder)
        used = false
        expired = false
        Self.savedDeadlines = []
        clear()
    }

    private func clear() {
        userId = nil
        portal = nil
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
