import Foundation

/// Opens everything in a course, so that `kept` has it for later. It goes one file at a time with a `pause` in
/// between, and skips the files that didn't change. Videos are apart, so that they never take the place of the rest.
/// ToledoSaver.kt does the same.
final class ToledoSaver {
    private static let maxDepth = 12
    private static let minRoom = 100_000_000

    /// The times that each course was last saved, by its id.
    static var times: [String: Date] {
        get { UserDefaults.standard.dictionary(forKey: "savedCourses") as? [String: Date] ?? [:] }
        set { UserDefaults.standard.set(newValue, forKey: "savedCourses") }
    }

    let toledo: Toledo
    let archive: Archive
    let kept: Kept
    let folder: URL
    let pause: Duration
    let onFile: (Int) async -> Void
    private var saved: Set<String> = []
    private var videos = false
    private var fits = true
    /// Only makes a list, see `everything`.
    private var found: [String]?

    init(toledo: Toledo, archive: Archive, kept: Kept, folder: URL, pause: Duration = .milliseconds(300), onFile: @escaping (Int) async -> Void = { _ in }) {
        (self.toledo, self.archive, self.kept, self.folder, self.pause, self.onFile) = (toledo, archive, kept, folder, pause, onFile)
    }

    /// Everything of an old `course` that is in `kept`: its files, and the answers of Toledo.
    static func everything(_ course: Course, userId: String?, kept: Kept) async -> [String] {
        final class Answers { var links: [String] = [] }
        let answers = Answers()
        let toledo = Toledo(cookies: { _ in nil }, kept: kept, offline: true) { answers.links.append($0) }
        let saver = ToledoSaver(toledo: toledo, archive: Archive(cookies: { _ in nil }, kept: kept), kept: kept, folder: FileManager.default.temporaryDirectory)
        saver.found = []
        _ = try? await saver.save(course, userId: userId)
        return (saver.found ?? []) + answers.links
    }

    /// Saves the courses that weren't saved in the last day. The archive isn't part of this, because KU Leuven asks to spare it.
    func saveAll(videos: Bool = false, now: Date = .now) async throws {
        let userId = try await toledo.userId()
        let courses = try await toledo.courses(userId)
        for course in courses.filter({ !$0.community }) + courses.filter(\.community) {
            let time = videos ? course.id + " videos" : course.id
            if let last = Self.times[time], now.timeIntervalSince(last) < 86_400 { continue }
            _ = try await save(course, userId: userId, videos: videos)
            Self.times[time] = now
        }
    }

    /// Saves the videos of a course, or everything else. False when some files were too large.
    func save(_ course: Course, userId: String?, videos: Bool = false) async throws -> Bool {
        self.videos = videos
        fits = true
        if !videos && !Archive.has(course.id) {
            _ = try await skipRefused { try await toledo.announcements(course) }
            if let userId { _ = try await skipRefused { try await toledo.grades(course.id, userId) } }
        }
        try await save(course.id, folder: nil, depth: 0)
        return fits
    }

    private func save(_ course: String, folder: String?, depth: Int) async throws {
        guard depth <= Self.maxDepth else { return }
        let inArchive = Archive.has(course)
        let items = try await skipRefused {
            try await inArchive ? archive.contents(course, folder: folder) : toledo.contents(course, folder: folder)
        } ?? []
        for item in items {
            for link in teacherLinks(item.html) where Toledo.isFile(link.url) && (videos || found != nil || !Kept.isVideo(link.name)) {
                try await save(link.url, name: nil, modified: item.modified)
            }
            if item.kind == .folder {
                try await save(course, folder: item.id, depth: depth + 1)
            } else if item.kind == .document || item.kind == .file {
                let attachments = try await skipRefused {
                    try await inArchive ? archive.attachments(course, item.id) : toledo.attachments(course, item.id)
                } ?? []
                for attachment in attachments {
                    guard let url = inArchive ? URL(string: attachment.id) : toledo.attachmentURL(course, item.id, attachment.id) else { continue }
                    try await save(url, name: attachment.name, modified: item.modified)
                }
            }
        }
    }

    private func save(_ url: URL, name: String?, modified: Date?) async throws {
        let link = url.absoluteString
        if found != nil {
            found?.append(link)
            return
        }
        if let name, Kept.isVideo(name) != videos { return }
        let date = kept.fileDate(link)
        // Saved before the app could turn it into a PDF. When that fails, it stays a presentation.
        let noPDF = "no pdf of " + link
        let slides = kept.fileName(link).map(Toledo.isSlides) == true && !Archive.isFile(url) && kept.date(noPDF) == nil
        if slides || date.map({ $0 < modified ?? .distantPast }) ?? true {
            // Otherwise it would push out the files that the student opened.
            if kept.room() < Self.minRoom { throw NoRoom() }
            do {
                // Asking for the size takes an extra request, so only for videos.
                let room = videos ? kept.largest() : nil
                guard let file = try await skipRefused({ try await toledo.download(url, to: folder, name: name, videos: videos, room: room) }) else { return }
                if Toledo.isSlides(file.lastPathComponent) { kept.keep(noPDF, Data()) }
                // It was too large to keep.
                if file.deletingLastPathComponent().lastPathComponent == folder.lastPathComponent { try? FileManager.default.removeItem(at: file) }
            } catch is NoRoom {
                fits = false
                return
            }
            try await Task.sleep(for: pause)
        }
        if saved.insert(link).inserted { await onFile(saved.count) }
    }

    /// One item that Toledo doesn't give must not stop the rest.
    private func skipRefused<Value>(_ load: () async throws -> Value) async throws -> Value? {
        do {
            return try await load()
        } catch is IsVideo {
            return nil
        } catch is NotKept {
            return nil
        } catch let refused as ToledoRefused where !refused.down {
            return nil
        }
    }
}
