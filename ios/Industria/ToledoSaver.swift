import Foundation

/// The space that the student gave Toledo files is used up.
struct NoRoom: Error {}

/// Opens everything in a course, so that `kept` has it for later. Videos stay out. It goes one file at a time with
/// a `pause` in between, and skips the files that didn't change. ToledoSaver.kt does the same.
struct ToledoSaver {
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
    var pause = Duration.milliseconds(300)
    var onFile: (Int) async -> Void = { _ in }

    /// Saves the courses that weren't saved in the last day. The archive isn't part of this, because KU Leuven asks to spare it.
    func saveAll(now: Date = .now) async throws {
        let userId = try await toledo.userId()
        let courses = try await toledo.courses(userId)
        for course in courses.filter({ !$0.community }) + courses.filter(\.community) {
            if let last = Self.times[course.id], now.timeIntervalSince(last) < 86_400 { continue }
            try await save(course, userId: userId)
            Self.times[course.id] = now
        }
    }

    func save(_ course: Course, userId: String?) async throws {
        if !Archive.has(course.id) {
            _ = try await skipRefused { try await toledo.announcements(course) }
            if let userId { _ = try await skipRefused { try await toledo.grades(course.id, userId) } }
        }
        var files = 0
        try await save(course.id, folder: nil, depth: 0, files: &files)
    }

    private func save(_ course: String, folder: String?, depth: Int, files: inout Int) async throws {
        guard depth <= Self.maxDepth else { return }
        let inArchive = Archive.has(course)
        let items = try await skipRefused {
            try await inArchive ? archive.contents(course, folder: folder) : toledo.contents(course, folder: folder)
        } ?? []
        for item in items {
            for link in teacherLinks(item.html) where Toledo.isFile(link.url) && !Kept.isVideo(link.name) {
                guard try await save(link.url, name: nil, modified: item.modified) else { continue }
                files += 1
                await onFile(files)
            }
            if item.kind == .folder {
                try await save(course, folder: item.id, depth: depth + 1, files: &files)
            } else if item.kind == .document || item.kind == .file {
                let attachments = try await skipRefused {
                    try await inArchive ? archive.attachments(course, item.id) : toledo.attachments(course, item.id)
                } ?? []
                for attachment in attachments {
                    guard let url = inArchive ? URL(string: attachment.id) : toledo.attachmentURL(course, item.id, attachment.id),
                          try await save(url, name: attachment.name, modified: item.modified) else { continue }
                    files += 1
                    await onFile(files)
                }
            }
        }
    }

    /// True when the file is on the phone.
    private func save(_ url: URL, name: String?, modified: Date?) async throws -> Bool {
        if let name, Kept.isVideo(name) { return false }
        let link = url.absoluteString
        if let saved = kept.fileDate(link), saved >= modified ?? .distantPast { return true }
        // Otherwise it would push out the files that the student opened.
        if kept.room() < Self.minRoom { throw NoRoom() }
        guard let file = try await skipRefused({ try await toledo.download(url, to: folder, name: name, videos: false) }) else { return false }
        // It was too large to keep.
        if file.deletingLastPathComponent().lastPathComponent == folder.lastPathComponent { try? FileManager.default.removeItem(at: file) }
        try await Task.sleep(for: pause)
        return true
    }

    /// One item that Toledo doesn't give must not stop the rest.
    private func skipRefused<Value>(_ load: () async throws -> Value) async throws -> Value? {
        do {
            return try await load()
        } catch is IsVideo {
            return nil
        } catch let refused as ToledoRefused where !refused.down {
            return nil
        }
    }
}
