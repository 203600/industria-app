import Foundation
import Observation
import UIKit

/// The student's Toledo data. What Toledo answered and the files the student opened stay on the phone until they
/// log out.
@MainActor
@Observable
final class ToledoModel {
    /// Nil until the student has logged in on this phone. Without a login now, the rest is what was kept.
    private(set) var userId: String?
    private(set) var courses: [Course] = []
    /// Courses that Toledo no longer has, of which something was kept.
    private(set) var old: [Course] = []
    /// Set before opening a link that isn't on the page of its course.
    var linkCourse: String?
    private(set) var news: [Announcement] = []
    private(set) var calendar: [CalendarEntry] = []
    /// Toledo answered, but not with the deadlines.
    private(set) var calendarFailed = false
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
    /// The course whose files the app is saving because the student asked, and how many it has.
    private(set) var saving: (course: String, files: Int)?
    private var savingOne: Task<Void, Error>?
    private var savingAll: Task<Void, Never>?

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

    /// What the app has of every course.
    var every: [Course] { courses + old + (archive ?? []) }
    private var oldCourses: OldCourses { OldCourses(kept: kept) }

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
        let kept = Kept(folder: URL.applicationSupportDirectory.appending(path: "toledo"), videos: { Settings.saved.toledoSaveVideos }) {
            let space = Settings.saved.toledoSpace
            return space == 0 ? .max : space * 1_000_000_000
        }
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
        old = [Course(id: "3", name: "Example course of last year", code: "C", community: false, lastOpened: nil)]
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

    /// Before the first login, so that a student doesn't end up on a login page that is down.
    func check() async {
        guard !demo, !used, !loading, !failed else { return }
        do {
            _ = try await api.userId()
            await refresh()
        } catch let refused as ToledoRefused where refused.down && !loading {
            (failed, down) = (true, true)
        } catch {
            // The student can still try to log in.
        }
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
        let old = await findOld(courses)
        if !signedIn { self.old = old }
    }

    /// The old courses that something was kept of.
    private func findOld(_ courses: [Course]) async -> [Course] {
        var found: [Course] = []
        for course in oldCourses.without(courses) where (try? await saved.contents(course.id)) != nil { found.append(course) }
        return found
    }

    /// Holds on to the files of courses that are no longer there.
    private func updateOld(before: [Course], _ courses: [Course], userId: String) async {
        let kept = kept
        oldCourses.remember(courses, before: before)
        let old = await findOld(courses)
        for course in old where !kept.holds(course.id) { kept.hold(course.id, await ToledoSaver.everything(course, userId: userId, kept: kept)) }
        self.old = old
    }

    /// Removes what the phone has of an old course. The student's own notes stay.
    func deleteOld(_ course: Course) async {
        old.removeAll { $0.id == course.id }
        guard !demo else { return }
        let all = await ToledoSaver.everything(course, userId: userId, kept: kept)
        oldCourses.forget(course.id)
        (all + [Gallery.link(course.id)]).forEach(kept.remove)
    }

    private static func latest(_ news: [Announcement]) -> [Announcement] {
        Array(news.sorted { ($0.posted ?? .distantPast) > ($1.posted ?? .distantPast) }.prefix(20))
    }

    /// Reads Toledo, or what was kept when that isn't possible. While Toledo is down, what was kept comes first,
    /// because it can take long to fail.
    private func read<Value>(_ course: Course? = nil, _ block: (Toledo) async throws -> Value) async throws -> Value {
        if let course, old.contains(course) { return try await block(saved) }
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
            var before = courses
            if let userId, userId != id {
                (before, old) = ([], [])
                ToledoSaver.times = [:]
                kept.clear()
                Watched.clear()
            }
            courses = try await api.courses(id)
            userId = id
            expired = false
            signedIn = true
            keptAt = .now
            await updateOld(before: before, courses, userId: id)
            async let items = try? api.calendar(from: Date().addingTimeInterval(-86_400))
            let api = api
            let all = await withTaskGroup(of: [Announcement].self) { group in
                // One course that fails must not hide the others.
                for course in courses.prefix(8) { group.addTask { (try? await api.announcements(course, limit: 5)) ?? [] } }
                return await group.reduce(into: []) { $0 += $1 }
            }
            news = Self.latest(all)
            let found = await items
            calendarFailed = found == nil
            if let items = found {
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
        if signedIn && !failed { saveAll() }
    }

    // MARK: Saving courses

    /// Saves the courses that weren't saved in the last day, while the app is open.
    func saveAll() {
        let settings = Settings.saved
        guard !demo, signedIn, settings.toledoSave else {
            savingAll?.cancel()
            savingAll = nil
            return
        }
        let before = savingAll
        before?.cancel()
        func saver(mobile: Bool) -> ToledoSaver {
            let configuration = URLSessionConfiguration.ephemeral
            configuration.allowsExpensiveNetworkAccess = mobile
            let toledo = Toledo(cookies: { await InAppWeb.cookieHeader(for: $0) }, configuration: configuration, kept: kept)
            return ToledoSaver(toledo: toledo, archive: archiveSite, kept: kept, folder: folder.appending(path: "saving"))
        }
        let files = saver(mobile: settings.toledoSaveMobile), videos = settings.toledoSaveVideos ? saver(mobile: false) : nil
        savingAll = Task {
            await before?.value
            // It goes on from here the next time the app opens Toledo.
            do {
                try await files.saveAll()
                try await videos?.saveAll(videos: true)
            } catch {}
        }
    }

    /// Saves all files of one course. Gives a message for the student when it stops.
    func save(_ course: Course) async -> String? {
        guard saving == nil else { return nil }
        saving = (course.id, 0)
        defer { saving = nil }
        let saver = ToledoSaver(toledo: api, archive: archiveSite, kept: kept, folder: folder.appending(path: "saving")) { [weak self] files in
            await self?.saved(files, of: course)
        }
        let userId = self.userId, demo = self.demo
        let task = Task {
            guard !demo else { return }
            let fits = try await saver.save(course, userId: userId)
            var videosFit = true
            if Settings.saved.toledoSaveVideos { videosFit = try await saver.save(course, userId: userId, videos: true) }
            if !fits || !videosFit { throw NoRoom() }
        }
        savingOne = task
        do {
            try await task.value
            let count = saving?.files ?? 0
            return t("Files on your phone: \(count)", "Bestanden op je telefoon: \(count)", "Fichiers sur ton téléphone : \(count)")
        } catch is NotSignedIn {
            return t("Log in to the archive again, then try once more", "Log opnieuw in bij het archief en probeer nog eens", "Reconnecte-toi aux archives, puis réessaie")
        } catch is NoRoom {
            return t("There's no more space for Toledo files. You can change that in the settings.", "Er is geen plaats meer voor Toledo-bestanden. Dat kun je aanpassen in de instellingen.", "Il n'y a plus de place pour les fichiers Toledo. Tu peux changer cela dans les réglages.")
        } catch {
            let count = saving?.files ?? 0
            return t("It stopped after \(count) files. Try again later to get the rest.", "Het stopte na \(count) bestanden. Probeer later opnieuw voor de rest.", "Arrêté après \(count) fichiers. Réessaie plus tard pour le reste.")
        }
    }

    private func saved(_ files: Int, of course: Course) { if saving?.course == course.id { saving = (course.id, files) } }

    /// Keeps to the space in the settings, and gives how many bytes are in use.
    func spaceChanged() async -> Int {
        let kept = self.kept
        return await Task.detached {
            if !Settings.saved.toledoSaveVideos { kept.removeVideos() }
            kept.makeRoom()
            return kept.size()
        }.value
    }

    func logOut() async {
        await InAppWeb.logOut(of: ["kuleuven.cloud", "kuleuven.be"])
        savingOne?.cancel()
        savingAll?.cancel()
        _ = await savingOne?.result
        await savingAll?.value
        (savingOne, savingAll) = (nil, nil)
        ToledoSaver.times = [:]
        try? FileManager.default.removeItem(at: folder)
        kept.clear()
        Watched.clear()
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
        old = []
        news = []
        calendar = []
    }

    // MARK: One course

    func contents(_ course: Course, _ folder: ContentItem?) async throws -> [ContentItem] {
        guard !demo else {
            if folder != nil { return [ContentItem(id: "4", title: "Week 1", html: "<p>Read this first.</p>", kind: .document, url: nil)] }
            return [ContentItem(id: "1", title: "Slides", html: "", kind: .folder, url: nil),
                    ContentItem(id: "2", title: "Practical information", html: "<p>Bring your <b>lab coat</b>. <a href='https://example.org'>Safety rules</a></p>", kind: .document, url: nil),
                    ContentItem(id: "3", title: "Quiz 1", html: "", kind: .task, url: nil),
                    ContentItem(id: "6", title: "Lesson recordings", html: "", kind: .recordings, url: nil),
                    ContentItem(id: "5", title: "Example lecture", html: "", kind: .link, url: Archive.playerPage + "1_example")]
        }
        if Archive.has(course.id) { return try await archiveSite.contents(course.id, folder: folder?.id) }
        return try await read(course) { try await $0.contents(course.id, folder: folder?.id) }
    }

    func recordings(_ course: Course) async throws -> [ContentItem] {
        guard !demo else {
            let found = #"{"items":[{"id":"1_example0","title":"Lesson 1: forces","length":"01:25:30"},{"id":"1_example1","title":"Lesson 2: moments and the balance of forces in a plane","length":"58:12"},{"id":"1_example2","title":"Exercises","length":""}],"more":false}"#
            return Gallery.answer(Data(found.utf8))?.recordings ?? []
        }
        if old.contains(course) { return GalleryReader(kept: kept).saved(course.id) }
        return try await GalleryReader(kept: kept).recordings(course.id)
    }

    func attachments(_ course: Course, _ item: ContentItem) async throws -> [Attachment] {
        if demo { return [Attachment(id: "9", name: "example.pdf")] }
        if Archive.has(course.id) { return try await archiveSite.attachments(course.id, item.id) }
        return try await read(course) { try await $0.attachments(course.id, item.id) }
    }

    func announcements(_ course: Course) async throws -> [Announcement] {
        demo ? news : try await read(course) { try await $0.announcements(course) }
    }

    func grades(_ course: Course) async throws -> [Grade] {
        guard !demo else {
            return [Grade(id: "1", title: "Lab report", score: "14.5 / 20", due: nil), Grade(id: "2", title: "Exam", score: nil, due: nil)]
        }
        guard let userId else { throw NotSignedIn() }
        return try await read(course) { try await $0.grades(course.id, userId) }
    }

    /// Stops with `IsVideo` when it's a video, unless the student asks for the whole one with `videos`.
    func download(_ url: URL, name: String? = nil, videos: Bool = false, course: Course? = nil) async throws -> URL {
        if demo, name?.hasSuffix(".pdf") == true { return try DemoFile.pdf(in: folder) }
        let file = try await read(course) { try await $0.download(url, to: folder, name: name, videos: videos) }
        // One that was kept, without internet.
        if !videos && Kept.isVideo(file.lastPathComponent) { throw IsVideo(name: file.lastPathComponent) }
        return file
    }

    func link(_ file: Attachment, _ course: Course, _ item: ContentItem) -> URL? {
        Archive.has(course.id) ? URL(string: file.id) : api.attachmentURL(course.id, item.id, file.id)
    }

    /// The versions of a video to share.
    func versions(_ video: Video) async throws -> [VideoFile] {
        if demo { return [502_000_000, 194_000_000].map { VideoFile(url: URL(string: "https://example.org/\($0)")!, name: video.name + ".mp4", size: $0) } }
        guard let recording = Archive.recording(video.url) else {
            if let file = keptVideo(video.url) { return [VideoFile(url: video.url, name: file.lastPathComponent, size: Int64(Kept.size(file)))] }
            return [VideoFile(url: video.url, name: video.name, size: max(0, try await api.find(video.url).size))]
        }
        var found: [VideoFile] = [], problem: Error = Web.Failure()
        // Not every recording has both.
        for url in Archive.streams(recording) where url.pathExtension == "mp4" {
            do {
                let size = max(0, try await publicSite.find(url).size)
                if !found.contains(where: { $0.size == size }) { found.append(VideoFile(url: url, name: video.name + ".mp4", size: size)) }
            } catch { problem = error }
        }
        if found.isEmpty { throw problem }
        return found
    }

    func download(_ version: VideoFile, _ transfer: Transfer) async throws -> URL {
        if let file = keptVideo(version.url) { return file }
        // Apart per video, because two can have the same name.
        let place = folder.appending(path: "share").appending(path: Kept.name(version.url.absoluteString))
        let ready = place.appending(path: Toledo.safeName(version.name))
        if FileManager.default.fileExists(atPath: ready.path) { return ready }
        if demo {
            try FileManager.default.createDirectory(at: place, withIntermediateDirectories: true)
            try Data("example".utf8).write(to: ready)
            return ready
        }
        if version.size > kept.free() { throw NoRoom() }
        if version.url.host == Self.recordingsHost { return try await publicSite.download(version.url, to: place, name: version.name, transfer: transfer) }
        return try await read { try await $0.download(version.url, to: place, name: version.name, transfer: transfer) }
    }

    private static let recordingsHost = "cdnapisec.kaltura.com"

    /// The site of the recordings gets no login cookies.
    private var publicSite: Toledo { Toledo(cookies: { _ in nil }) }

    private func keptVideo(_ url: URL) -> URL? { kept.file(url.absoluteString).flatMap { Kept.isVideo($0.lastPathComponent) ? $0 : nil } }

    /// Where a video plays from: the phone when it was kept, or else its site.
    func streams(_ url: URL) async throws -> [URL] {
        // Apple's own example, with subtitles.
        if demo { return [URL(string: "https://devstreaming-cdn.apple.com/videos/streaming/examples/bipbop_16x9/bipbop_16x9_variant.m3u8")!] }
        if let recording = Archive.recording(url) { return Archive.streams(recording) }
        if let file = keptVideo(url) { return [file] }
        return [try await api.find(url).url]
    }
}

/// The file that every course has in the interface tests.
private enum DemoFile {
    static func pdf(in folder: URL) throws -> URL {
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let file = folder.appending(path: "example.pdf")
        try UIGraphicsPDFRenderer(bounds: CGRect(x: 0, y: 0, width: 960, height: 540)).writePDF(to: file) { context in
            for title in ["Example slides", "Forces", "Moments"] {
                context.beginPage()
                NSString(string: title).draw(at: CGPoint(x: 80, y: 70), withAttributes: [.font: UIFont.boldSystemFont(ofSize: 54)])
                NSString(string: "Made up for the interface tests").draw(at: CGPoint(x: 80, y: 160), withAttributes: [.font: UIFont.systemFont(ofSize: 30)])
            }
        }
        return file
    }
}
