import Foundation
import PDFKit
import PencilKit
import UIKit

/// A zip with a PDF of every note. NoteExport.kt does the same.
enum NoteExport {
    struct Result {
        let zip: URL
        let count: Int
        /// The titles of the notes that didn't work.
        let missing: [String]
    }

    /// The notes of one `course`, or all of them with a folder per course.
    static func zip(_ notes: [Note], in store: NoteStore, course: String?) async throws -> Result {
        let base = URL.cachesDirectory.appending(path: "downloads/export"), files = FileManager.default
        try? files.removeItem(at: base)
        let folder = base.appending(path: name(course ?? notesName))
        try files.createDirectory(at: folder, withIntermediateDirectories: true)
        var taken = Set<String>(), missing: [String] = []
        for note in notes where course == nil || note.course == course {
            try Task.checkCancellation()
            let place = course == nil ? folder.appending(path: name(note.course ?? t("No course", "Geen vak", "Aucun cours"))) : folder
            let title = place.lastPathComponent + "/" + name(note.title)
            // Windows sees no difference between capitals and small letters.
            let path = (1...).lazy.map { $0 == 1 ? title : "\(title) (\($0))" }.first { !taken.contains($0.lowercased()) }!
            do {
                try files.createDirectory(at: place, withIntermediateDirectories: true)
                let pdf = PDFDocument(url: store.file(note.id))
                if pdf == nil && note.pages.contains(where: { $0.pdf != nil }) { throw CocoaError(.fileReadCorruptFile) }
                try PageArt.write(note, pdf, to: place.appending(path: String(path.dropFirst(place.lastPathComponent.count + 1)) + ".pdf"), drawing: { store.drawing(note.id, page: $0) }) { UIImage(contentsOfFile: store.picture(note.id, $0).path) }
                taken.insert(path.lowercased())
            } catch {
                missing.append(note.title)
            }
        }
        // iOS makes a zip of a folder when an app asks to upload it.
        let target = base.appending(path: folder.lastPathComponent + ".zip")
        var problem: NSError?, failure: Error?
        NSFileCoordinator().coordinate(readingItemAt: folder, options: .forUploading, error: &problem) { zip in
            do { try files.copyItem(at: zip, to: target) } catch { failure = error }
        }
        if let error = problem ?? failure { throw error }
        try? files.removeItem(at: folder)
        return Result(zip: target, count: taken.count, missing: missing)
    }

    private static func name(_ title: String) -> String { Toledo.safeName(title.isEmpty ? "Note" : title) }
}
