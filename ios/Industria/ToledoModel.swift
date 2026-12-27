import Foundation
import Observation

/// The student's Toledo data. What Toledo answered and the files the student opened stay on the phone until they
/// log out, except videos.
@MainActor
@Observable
final class ToledoModel {
    /// Nil until the student has logged in on this phone. Without a login now, the rest is what was kept.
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
    /// Toledo accepted the login since the app started.
    private(set) var signedIn = false
    /// When Toledo last answered, for what was kept.
    private(set) var keptAt: Date?
    /// From KU Leuven's temporary archive. Nil when the student isn't logged in there.
    private(set) var archive: [Course]?

    private let demo: Bool
    private let api: Toledo
    /// Reads only what was kept.
    private let saved: Toledo
    private let archiveSite: Archive
    /// The app's folder isn't in the iPhone's backup.
    private let kept: Kept
    private let folder = URL.cachesDirectory.appending(path: "downloads")
    private var used: Bool {
        get { UserDefaults.standard.bool(forKey: "toledoUsed") }
        set { UserDefaults.standard.set(newValue, forKey: "toledoUsed") }
    }

    /// There are courses to show, maybe from an earlier time.
    var known: Bool { userId != nil }

    /// Toledo can't be read now, so this shows what was kept on the phone.
    var offline: Bool { known && (!signedIn || failed) }

    /// The archive has older files, so it's only for when Toledo can't be read.
    var archived: [Course] { signedIn && !failed ? [] : archive ?? [] }

    /// Without the announcements that `news` already has, with their text.
    var updates: [ToledoUpdate] {
        let titles = Set(news.map(\.title))
        return (portal?.updates ?? []).filter { $0.kind != .announcement || !titles.contains($0.title) }
    }

    /// The course that `update` is about, when Blackboard gave the courses.
    func course(of update: ToledoUpdate) -> Course? {
        courses.first { $0.code == update.courseCode } ?? courses.first { $0.name == update.course }
            ?? archived.first { $0.code == update.courseCode || $0.name == update.course }
    }

    init(demo: Bool) {
        self.demo = demo
        let kept = Kept(folder: URL.applicationSupportDirectory.appending(path: "toledo"))
        self.kept = kept
        api = Toledo(cookies: { await InAppWeb.cookieHeader(for: $0) }, kept: kept)
        saved = Toledo(cookies: { _ in nil }, kept: kept, offline: true)
        archiveSite = Archive(cookies: { await InAppWeb.cookieHeader(for: $0) }, kept: kept)
        guard demo else {
            // What isn't kept, such as videos, is only here while the app runs.
            try? FileManager.default.removeItem(at: folder)
            return
        }
        if ProcessInfo.processInfo.arguments.contains("-toledo-down") { (failed, down) = (true, true) }
        if ProcessInfo.processInfo.arguments.contains("-toledo-archive") {
            archive = [Course(id: "archive A", name: "Example course A", code: "A", community: false, lastOpened: nil),
                       Course(id: "archive B", name: "Example community", code: "B", community: true, lastOpened: nil)]
        }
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
        signedIn = !ProcessInfo.processInfo.arguments.contains("-toledo-kept")
        if !signedIn { (failed, keptAt) = (true, leuvenDate(2027, 2, 8, 11)) }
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
        guard used, !signedIn else { return }
        if !demo && !known { await showSaved() }
        await refresh()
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

    /// What was kept, until Toledo answers.
    private func showSaved() async {
        var portal = try? await saved.portal()
        // The number of unread emails changes all the time.
        portal?.unreadMail = nil
        let id = try? await saved.userId()
        var courses: [Course]?
        if let id { courses = try? await saved.courses(id) }
        var news: [Announcement] = []
        for course in (courses ?? []).prefix(8) {
            if let more = try? await saved.announcements(course, limit: 5) { news.append(contentsOf: more) }
        }
        guard !signedIn, !loading else { return }
        self.portal = portal
        guard let id, let courses else { return }
        (userId, self.courses, self.news, calendar, keptAt) = (id, courses, Self.latest(news), Self.savedDeadlines, saved.keptAt)
    }

    private static func latest(_ news: [Announcement]) -> [Announcement] {
        Array(news.sorted { ($0.posted ?? .distantPast) > ($1.posted ?? .distantPast) }.prefix(20))
    }

    /// Reads Toledo, or what was kept when that isn't possible. While Toledo is down, what was kept comes first,
    /// because it can take long to fail.
    private func read<Value>(_ block: (Toledo) async throws -> Value) async throws -> Value {
        if offline, let value = try? await block(saved) { return value }
        do {
            return try await block(api)
        } catch {
            if error is NotSignedIn { (signedIn, expired) = (false, true) }
            guard let value = try? await block(saved) else { throw error }
            return value
        }
    }

    private func loadArchive() async {
        do {
            archive = try await archiveSite.courses()
            used = true
        } catch is NotSignedIn {
            archive = nil
        } catch {
            // The last version stays.
        }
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
            // Someone else logged in on this phone.
            if let userId, userId != id { kept.clear() }
            courses = try await api.courses(id)
            userId = id
            expired = false
            signedIn = true
            keptAt = .now
            async let items = try? api.calendar(from: Date().addingTimeInterval(-86_400))
            let api = api
            let all = await withTaskGroup(of: [Announcement].self) { group in
                // One course that fails must not hide the others.
                for course in courses.prefix(8) { group.addTask { (try? await api.announcements(course, limit: 5)) ?? [] } }
                return await group.reduce(into: []) { $0 += $1 }
            }
            news = Self.latest(all)
            if let items = await items {
                calendar = items
                Self.savedDeadlines = items
            }
        } catch is NotSignedIn {
            signedIn = false
            expired = used
        } catch {
            failed = true
            down = (error as? ToledoRefused)?.down == true
            await loadArchive()
        }
    }

    func logOut() async {
        await InAppWeb.logOut(of: ["kuleuven.cloud", "kuleuven.be"])
        try? FileManager.default.removeItem(at: folder)
        kept.clear()
        archive = nil
        keptAt = nil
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
        signedIn = false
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
        if Archive.has(course.id) { return try await archiveSite.contents(course.id, folder: folder?.id) }
        return try await read { try await $0.contents(course.id, folder: folder?.id) }
    }

    func attachments(_ course: Course, _ item: ContentItem) async throws -> [Attachment] {
        if demo { return [Attachment(id: "9", name: "example.pdf")] }
        if Archive.has(course.id) { return try await archiveSite.attachments(course.id, item.id) }
        return try await read { try await $0.attachments(course.id, item.id) }
    }

    func announcements(_ course: Course) async throws -> [Announcement] {
        demo ? news : try await read { try await $0.announcements(course) }
    }

    func grades(_ course: Course) async throws -> [Grade] {
        guard !demo else {
            return [Grade(id: "1", title: "Lab report", score: "14.5 / 20", due: nil), Grade(id: "2", title: "Exam", score: nil, due: nil)]
        }
        guard let userId else { throw NotSignedIn() }
        return try await read { try await $0.grades(course.id, userId) }
    }

    func download(_ url: URL, name: String? = nil) async throws -> URL {
        try await read { try await $0.download(url, to: folder, name: name) }
    }

    func download(_ file: Attachment, _ course: Course, _ item: ContentItem) async throws -> URL {
        guard let url = Archive.has(course.id) ? URL(string: file.id) : api.attachmentURL(course.id, item.id, file.id) else { throw Web.Failure() }
        return try await download(url, name: file.name)
    }
}
