import Foundation
import Observation
import PDFKit
import PencilKit

/// What an empty page looks like.
enum Paper: String, Codable, CaseIterable {
    case lined, squared, dotted, plain

    var label: String {
        switch self {
        case .lined: return t("Lined", "Gelijnd", "Ligné")
        case .squared: return t("Squared", "Geruit", "Quadrillé")
        case .dotted: return t("Dotted", "Met puntjes", "Pointillé")
        case .plain: return t("Plain", "Blanco", "Uni")
        }
    }
}

/// Typed text or a picture on a page. What the Pencil writes is a drawing, apart from this.
struct NoteItem: Codable, Identifiable, Equatable {
    var id = UUID()
    var text: String?
    /// The name of the file with the picture.
    var picture: String?
    var frame: CGRect
    var size = 22.0
    var color: UInt32 = 0x111111
}

/// Page `pdf` of the note's file, or an empty page. `ratio` is its height for a width of 1.
struct NotePage: Codable, Identifiable, Equatable {
    static let a4 = 1.414
    let id: Int
    var pdf: Int?
    var ratio = NotePage.a4
    var paper = Paper.lined
    var items: [NoteItem] = []
}

struct Note: Codable, Identifiable, Equatable {
    let id: String
    var title: String
    var course: String?
    /// The app made up the title, so it can still follow what the student types.
    var auto = false
    var changed = Date.now
    var pages = [NotePage(id: 0)]

    /// A name for a new note about `subject`, such as "Statics, Tue 29 Dec". Note.title in Notes.kt has the same rules.
    static func title(_ subject: String?, day: String, taken: Set<String>) -> String {
        // Toledo puts codes behind the names of some courses.
        let plain = subject?.replacingOccurrences(of: #"\s*[\[(][A-Z0-9\-_:.]+[\])]$"#, with: "", options: .regularExpression).trimmingCharacters(in: .whitespaces) ?? ""
        let name = "\(plain.isEmpty ? t("Note", "Notitie", "Note") : plain), \(day)"
        guard taken.contains(name) else { return name }
        return (2...).lazy.map { "\(name) (\($0))" }.first { !taken.contains($0) }!
    }

    /// The name of a note that comes from `file`. Samsung Notes puts the date and time at the end.
    static func title(file: String) -> String {
        let name = file.replacingOccurrences(of: #"(?i)\.pdf$"#, with: "", options: .regularExpression)
            .replacingOccurrences(of: #"_\d{6}_\d{6}$"#, with: "", options: .regularExpression)
            .replacingOccurrences(of: "_", with: " ").trimmingCharacters(in: .whitespaces)
        return name.isEmpty ? t("Note", "Notitie", "Note") : name
    }

    /// Takes its title from the first typed text, when the student didn't name it.
    mutating func rename() {
        guard auto else { return }
        for page in pages {
            let texts = page.items.filter { $0.text?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty == false }
            guard let first = texts.min(by: { $0.frame.minY < $1.frame.minY })?.text else { continue }
            let line = first.trimmingCharacters(in: .whitespacesAndNewlines).components(separatedBy: .newlines)[0].trimmingCharacters(in: .whitespaces)
            title = line.count <= 50 ? line : line.prefix(50).split(separator: " ").dropLast().joined(separator: " ") + "…"
            return
        }
    }

    /// An empty page of the same shape, after page number `index`.
    mutating func addPage(after index: Int, _ paper: Paper) {
        let page = NotePage(id: (pages.map(\.id).max() ?? -1) + 1, ratio: pages.indices.contains(index) ? pages[index].ratio : NotePage.a4, paper: paper)
        pages.insert(page, at: min(index + 1, pages.count))
    }

    /// For a newer version of the file, whose pages have these `ratios`. What was written stays on its page: `written` has the ids of the pages with something on them.
    mutating func fit(_ ratios: [Double], written: Set<Int>) {
        let known = Set(pages.compactMap(\.pdf))
        var next = (pages.map(\.id).max() ?? -1) + 1
        pages = pages.compactMap { page in
            guard let number = page.pdf else { return page }
            var page = page
            if ratios.indices.contains(number) { page.ratio = ratios[number] } else {
                if page.items.isEmpty && !written.contains(page.id) { return nil }
                page.pdf = nil
            }
            return page
        }
        for number in ratios.indices where !known.contains(number) {
            pages.append(NotePage(id: next, pdf: number, ratio: ratios[number]))
            next += 1
        }
    }
}

/// The student's notes, each in a folder of its own. They aren't on Toledo, so logging out there leaves them. They
/// are in the iPad's backup, because they exist nowhere else.
struct NoteStore: Sendable {
    static let standard = NoteStore(folder: URL.documentsDirectory.appending(path: "notes"))
    let folder: URL

    static func newId() -> String { UUID().uuidString }

    /// The note on a file from Toledo always has the same id.
    static func id(for link: String) -> String { Kept.name(link) }

    private func place(_ id: String) -> URL { folder.appending(path: id) }
    private func about(_ id: String) -> URL { place(id).appending(path: "note.json") }
    func file(_ id: String) -> URL { place(id).appending(path: "file.pdf") }
    func picture(_ id: String, _ name: String) -> URL { place(id).appending(path: name) }
    private func drawing(_ id: String, _ page: Int) -> URL { place(id).appending(path: "page-\(page).drawing") }

    func all() -> [Note] {
        let ids = (try? FileManager.default.contentsOfDirectory(atPath: folder.path)) ?? []
        return ids.compactMap(find).sorted { $0.changed > $1.changed }
    }

    func find(_ id: String) -> Note? { (try? Data(contentsOf: about(id))).flatMap { try? JSONDecoder().decode(Note.self, from: $0) } }

    /// The first time, it also keeps a copy of the `pdf`.
    func save(_ note: Note, pdf: URL? = nil) throws {
        try FileManager.default.createDirectory(at: place(note.id), withIntermediateDirectories: true)
        if let pdf, !FileManager.default.fileExists(atPath: file(note.id).path) { try replaceFile(note.id, with: pdf) }
        try JSONEncoder().encode(note).write(to: about(note.id), options: .atomic)
    }

    func replaceFile(_ id: String, with pdf: URL) throws { try Data(contentsOf: pdf).write(to: file(id), options: .atomic) }

    func drawingData(_ id: String, _ page: Int) -> Data? { try? Data(contentsOf: drawing(id, page)) }
    func drawing(_ id: String, page: Int) -> PKDrawing { drawingData(id, page).flatMap { try? PKDrawing(data: $0) } ?? PKDrawing() }

    func save(_ id: String, page: Int, _ data: Data) throws { try data.write(to: drawing(id, page), options: .atomic) }

    func delete(_ id: String) { try? FileManager.default.removeItem(at: place(id)) }

    func erase() { try? FileManager.default.removeItem(at: folder) }
}

/// A note to open. `file` is what Toledo has now, for a note on a file.
struct OpenNote: Identifiable {
    let id: String
    var title = ""
    var course: String?
    var file: URL?
    var auto = false
}

/// The list of notes, for every screen that shows it.
@MainActor
@Observable
final class NoteShelf {
    let store: NoteStore
    private(set) var all: [Note] = []
    /// The note on the screen.
    var shown: OpenNote?

    init(store: NoteStore) {
        self.store = store
        load()
    }

    /// Notes are for an iPad.
    static var fits: Bool { UIDevice.current.userInterfaceIdiom == .pad }

    func load() { all = store.all() }

    /// Makes a new note. Without a `course`, the `lesson` that is on now says what it is about.
    func new(course: String?, lesson: String?, courses: [String], day: Date) {
        let title = Note.title(course ?? lesson, day: day.short, taken: Set(all.map(\.title)))
        shown = OpenNote(id: NoteStore.newId(), title: title, course: course ?? lesson.flatMap { courses.contains($0) ? $0 : nil }, auto: true)
    }

    /// Opens a downloaded file to write on. False when the app can't show it, such as with a password.
    func open(_ file: URL, link: String, course: String?) -> Bool {
        guard Self.fits, file.pathExtension.lowercased() == "pdf", let pdf = PDFDocument(url: file), !pdf.isLocked, pdf.pageCount > 0 else { return false }
        shown = OpenNote(id: NoteStore.id(for: link), title: Note.title(file: file.lastPathComponent), course: course, file: file)
        return true
    }

    /// Makes a note of each PDF, and gives how many worked.
    func add(_ files: [URL], course: String?) -> [Note] {
        let made: [Note] = files.compactMap { file in
            let outside = file.startAccessingSecurityScopedResource()
            defer { if outside { file.stopAccessingSecurityScopedResource() } }
            guard let pdf = PDFDocument(url: file), !pdf.isLocked, pdf.pageCount > 0 else { return nil }
            let note = Note(id: NoteStore.newId(), title: Note.title(file: file.lastPathComponent), course: course, pages: PageArt.pages(pdf))
            return (try? store.save(note, pdf: file)) == nil ? nil : note
        }
        load()
        return made
    }

    func change(_ note: Note, _ change: (inout Note) -> Void) {
        guard var saved = store.find(note.id) else { return }
        change(&saved)
        try? store.save(saved)
        load()
    }

    func delete(_ note: Note) {
        store.delete(note.id)
        load()
    }
}
