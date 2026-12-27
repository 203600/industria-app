import CryptoKit
import Foundation

/// What the student opened, kept in the app's own storage so that it also opens without internet or while a site
/// is down. Videos are too large for this. The Android app has the same in Kept.kt.
struct Kept: Sendable {
    /// For pages that anyone can read.
    static let pages = Kept(folder: URL.cachesDirectory.appending(path: "pages"))
    private static let videos: Set = ["mp4", "m4v", "mov", "avi", "mkv", "webm", "wmv", "flv", "mpg", "mpeg", "3gp", "ogv"]

    let folder: URL
    /// What has to stay free on the iPhone.
    var spare = 1_000_000_000
    /// How many bytes this may take.
    var limit: @Sendable () -> Int = { 100_000_000 }

    private var texts: URL { folder.appending(path: "texts") }
    private var files: URL { folder.appending(path: "files") }

    static func isVideo(_ name: String) -> Bool { videos.contains((name as NSString).pathExtension.lowercased()) }

    private static func name(_ link: String) -> String {
        String(SHA256.hash(data: Data(link.utf8)).map { String(format: "%02x", $0) }.joined().prefix(40))
    }

    /// None of this belongs in the iPhone's backup.
    private func create(_ place: URL) throws {
        try FileManager.default.createDirectory(at: place, withIntermediateDirectories: true)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        var folder = folder
        try? folder.setResourceValues(values)
    }

    func data(_ link: String) -> Data? { try? Data(contentsOf: texts.appending(path: Self.name(link))) }

    /// When the answer from `link` was last read from the site.
    func date(_ link: String) -> Date? { Self.modified(texts.appending(path: Self.name(link))) }

    /// Without room on the phone, the app works on without keeping it.
    func keep(_ link: String, _ data: Data) {
        try? create(texts)
        try? data.write(to: texts.appending(path: Self.name(link)), options: .atomic)
    }

    /// The file that was downloaded from `link`.
    func file(_ link: String) -> URL? {
        let place = files.appending(path: Self.name(link))
        guard let file = Self.inside(place).first else { return nil }
        touch(place)
        return file
    }

    /// Moves a downloaded `file` here. Videos stay where they are.
    func keep(_ link: String, file: URL) -> URL {
        if Self.isVideo(file.lastPathComponent) || Self.size(file) > limit() / 4 { return file }
        let place = files.appending(path: Self.name(link))
        let target = place.appending(path: file.lastPathComponent)
        do {
            try create(place)
            for old in Self.inside(place) { try FileManager.default.removeItem(at: old) }
            try FileManager.default.moveItem(at: file, to: target)
        } catch {
            return file
        }
        touch(place)
        makeRoom(newest: place)
        return target
    }

    func clear() { try? FileManager.default.removeItem(at: folder) }

    /// When the file from `link` was downloaded.
    func fileDate(_ link: String) -> Date? { Self.inside(files.appending(path: Self.name(link))).first.flatMap(Self.modified) }

    func size() -> Int {
        Self.inside(files).map { Self.inside($0).map(Self.size).reduce(0, +) }.reduce(0, +) + Self.inside(texts).map(Self.size).reduce(0, +)
    }

    /// How many bytes can be added, so that the iPhone itself doesn't run out of space either.
    func room() -> Int {
        let free = (try? FileManager.default.attributesOfFileSystem(forPath: NSHomeDirectory())[.systemFreeSize] as? NSNumber)?.intValue ?? 0
        return min(limit() - size(), free - spare)
    }

    /// Keeps to the space that the student chose. The files that weren't opened for the longest time go first.
    func makeRoom(newest: URL? = nil) {
        var room = self.room()
        guard room < 0 else { return }
        let places = Self.inside(files).filter { $0.lastPathComponent != newest?.lastPathComponent }
            .map { (place: $0, opened: Self.modified($0) ?? .distantPast) }.sorted { $0.opened < $1.opened }
        for old in places where room < 0 {
            room += Self.inside(old.place).map(Self.size).reduce(0, +)
            try? FileManager.default.removeItem(at: old.place)
        }
    }

    private func touch(_ place: URL) { try? FileManager.default.setAttributes([.modificationDate: Date()], ofItemAtPath: place.path) }

    private static func inside(_ folder: URL) -> [URL] {
        (try? FileManager.default.contentsOfDirectory(at: folder, includingPropertiesForKeys: nil)) ?? []
    }

    private static func size(_ file: URL) -> Int {
        ((try? FileManager.default.attributesOfItem(atPath: file.path))?[.size] as? NSNumber)?.intValue ?? 0
    }

    private static func modified(_ file: URL) -> Date? {
        (try? FileManager.default.attributesOfItem(atPath: file.path))?[.modificationDate] as? Date
    }
}
