import CryptoKit
import Foundation

/// What the student opened, kept in the app's own storage so that it also opens without internet or while a site
/// is down. Videos are large, so they only stay when the student wants `videos`. The Android app has the same in Kept.kt.
struct Kept: Sendable {
    /// For pages that anyone can read.
    static let pages = Kept(folder: URL.cachesDirectory.appending(path: "pages"))
    private static let videoTypes: Set = ["mp4", "m4v", "mov", "avi", "mkv", "webm", "wmv", "flv", "mpg", "mpeg", "3gp", "ogv"]

    let folder: URL
    /// What has to stay free on the iPhone.
    var spare = 1_000_000_000
    var videos: @Sendable () -> Bool = { false }
    /// How many bytes this may take.
    var limit: @Sendable () -> Int = { 100_000_000 }

    private var texts: URL { folder.appending(path: "texts") }
    private var files: URL { folder.appending(path: "files") }

    static func isVideo(_ name: String) -> Bool { videoTypes.contains((name as NSString).pathExtension.lowercased()) }

    static func name(_ link: String) -> String {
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

    /// Moves a downloaded `file` here, or leaves it where it is when it doesn't belong here.
    func keep(_ link: String, file: URL) -> URL {
        if Self.isVideo(file.lastPathComponent) && !videos() || Self.size(file) > limit() / 4 { return file }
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

    /// Never makes room by removing the files from `links`, because they can't be downloaded again. `group` is what they belong to.
    func hold(_ group: String, _ links: [String]) {
        var all = holds()
        all[group] = links.map(Self.name)
        write(all)
    }

    func holds(_ group: String) -> Bool { holds()[group] != nil }

    /// The files of `group` are like any other again.
    func release(_ group: String) {
        var all = holds()
        if all.removeValue(forKey: group) != nil { write(all) }
    }

    func remove(_ link: String) {
        for place in [texts, files] { try? FileManager.default.removeItem(at: place.appending(path: Self.name(link))) }
    }

    private static let held = "held files"
    private func holds() -> [String: [String]] { data(Self.held).flatMap { try? JSONDecoder().decode([String: [String]].self, from: $0) } ?? [:] }
    private func write(_ holds: [String: [String]]) { if let data = try? JSONEncoder().encode(holds) { keep(Self.held, data) } }
    private func heldFiles() -> Set<String> { Set(holds().values.joined()) }

    func clear() { try? FileManager.default.removeItem(at: folder) }

    /// When the file from `link` was downloaded.
    func fileName(_ link: String) -> String? { Self.inside(files.appending(path: Self.name(link))).first?.lastPathComponent }

    func fileDate(_ link: String) -> Date? { Self.inside(files.appending(path: Self.name(link))).first.flatMap(Self.modified) }

    func size() -> Int {
        Self.inside(files).map { Self.inside($0).map(Self.size).reduce(0, +) }.reduce(0, +) + Self.inside(texts).map(Self.size).reduce(0, +)
    }

    /// How many bytes can be added, so that the iPhone itself doesn't run out of space either.
    func room() -> Int {
        min(limit() - size(), free())
    }

    /// What the app may still use of the iPhone.
    func free() -> Int {
        ((try? FileManager.default.attributesOfFileSystem(forPath: NSHomeDirectory())[.systemFreeSize] as? NSNumber)?.intValue ?? 0) - spare
    }

    /// The size of the largest file that fits now.
    func largest() -> Int { min(room(), limit() / 4) }

    func removeVideos() {
        let held = heldFiles()
        for place in Self.inside(files) where !held.contains(place.lastPathComponent) && Self.inside(place).contains(where: { Self.isVideo($0.lastPathComponent) }) {
            try? FileManager.default.removeItem(at: place)
        }
    }

    /// Keeps to the space that the student chose. The files that weren't opened for the longest time go first.
    func makeRoom(newest: URL? = nil) {
        var room = self.room()
        guard room < 0 else { return }
        let held = heldFiles()
        let places = Self.inside(files).filter { $0.lastPathComponent != newest?.lastPathComponent && !held.contains($0.lastPathComponent) }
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

    static func size(_ file: URL) -> Int {
        ((try? FileManager.default.attributesOfItem(atPath: file.path))?[.size] as? NSNumber)?.intValue ?? 0
    }

    private static func modified(_ file: URL) -> Date? {
        (try? FileManager.default.attributesOfItem(atPath: file.path))?[.modificationDate] as? Date
    }
}
