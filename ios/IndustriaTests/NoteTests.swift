import PDFKit
import PencilKit
import XCTest
@testable import Industria

/// The same tests as in NotesTest.kt, as far as they aren't about the pens.
final class NoteTests: XCTestCase {
    private var folder: URL!
    private var store: NoteStore { NoteStore(folder: folder.appending(path: "notes")) }

    override func setUpWithError() throws {
        folder = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString)
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        Lang.use("en")
    }

    override func tearDown() { try? FileManager.default.removeItem(at: folder) }

    private func line(_ from: CGPoint, _ to: CGPoint, _ color: UIColor = .red, width: CGFloat = 8) -> PKDrawing {
        let points = (0...20).map { i in
            let part = CGFloat(i) / 20
            return PKStrokePoint(location: CGPoint(x: from.x + (to.x - from.x) * part, y: from.y + (to.y - from.y) * part), timeOffset: Double(part), size: CGSize(width: width, height: width), opacity: 1, force: 1, azimuth: 0, altitude: .pi / 2)
        }
        return PKDrawing(strokes: [PKStroke(ink: PKInk(.pen, color: color), path: PKStrokePath(controlPoints: points, creationDate: .now))])
    }

    /// A PDF with a black square in the top left corner of each page, as people see it.
    private func pdf(_ turns: [Int], _ name: String = "source.pdf") throws -> URL {
        let file = folder.appending(path: name), size = CGSize(width: 400, height: 200)
        try UIGraphicsPDFRenderer(bounds: CGRect(origin: .zero, size: size)).writePDF(to: file) { context in
            for turn in turns {
                context.beginPage()
                UIColor.black.setFill()
                let corner = [0: CGPoint.zero, 90: CGPoint(x: 0, y: 160), 180: CGPoint(x: 360, y: 160), 270: CGPoint(x: 360, y: 0)][turn]!
                context.fill(CGRect(origin: corner, size: CGSize(width: 40, height: 40)))
            }
        }
        let document = try XCTUnwrap(PDFDocument(url: file))
        for (i, turn) in turns.enumerated() { document.page(at: i)!.rotation = turn }
        XCTAssertTrue(document.write(to: file))
        return file
    }

    private func color(_ image: UIImage, _ x: CGFloat, _ y: CGFloat) -> [Int] {
        var pixel = [UInt8](repeating: 0, count: 4)
        let context = CGContext(data: &pixel, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4, space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
        let size = CGSize(width: image.cgImage!.width, height: image.cgImage!.height)
        context.draw(image.cgImage!, in: CGRect(x: -x * size.width, y: -(1 - y) * size.height, width: size.width, height: size.height))
        return pixel.prefix(3).map(Int.init)
    }

    func testKeepsNotesAndFindsThemAgain() throws {
        var note = Note(id: "a", title: "Lecture", course: "Example course", pages: [NotePage(id: 0, pdf: 0, ratio: 0.5), NotePage(id: 1, pdf: 1, ratio: 0.5)])
        try store.save(note, pdf: pdf([0, 0]))
        try store.save("a", page: 1, line(.zero, CGPoint(x: 100, y: 0)).dataRepresentation())
        note.addPage(after: 0, .dotted)
        note.pages[1].items = [NoteItem(text: "é 🙂", frame: CGRect(x: 1, y: 2, width: 30, height: 40))]
        try store.save(note)
        XCTAssertEqual(store.find("a"), note)
        XCTAssertEqual(store.find("a")?.pages.map(\.pdf), [0, nil, 1])
        XCTAssertEqual(store.drawing("a", page: 1).strokes.count, 1)
        XCTAssertEqual(store.drawing("a", page: 0).strokes.count, 0)
        XCTAssertEqual(PDFDocument(url: store.file("a"))?.pageCount, 2)
        store.delete("a")
        XCTAssertEqual(store.all(), [])
    }

    func testGivesNotesAName() {
        XCTAssertEqual(Note.title("Statics [B-KUL-T1]", day: "Tue 9 Feb", taken: []), "Statics, Tue 9 Feb")
        XCTAssertEqual(Note.title(nil, day: "Tue 9 Feb", taken: ["Note, Tue 9 Feb", "Note, Tue 9 Feb (2)"]), "Note, Tue 9 Feb (3)")
        XCTAssertEqual(Note.title(file: "Statics_chapter_2_261229_152000.pdf"), "Statics chapter 2")
        var note = Note(id: "a", title: "Statics, Tue 9 Feb", auto: true)
        note.pages[0].items = [NoteItem(text: "Below", frame: CGRect(x: 0, y: 90, width: 1, height: 1)), NoteItem(text: " Moments\nof forces", frame: CGRect(x: 0, y: 10, width: 1, height: 1))]
        note.rename()
        XCTAssertEqual(note.title, "Moments")
        note.auto = false
        note.title = "Own"
        note.rename()
        XCTAssertEqual(note.title, "Own")
    }

    func testANewerFileKeepsWhatWasWritten() {
        var note = Note(id: "a", title: "", pages: (0..<4).map { NotePage(id: $0, pdf: $0, ratio: 0.5) })
        note.addPage(after: 0, .plain)
        var shorter = note
        shorter.fit([0.7, 0.7], written: [2])
        // The third page is gone, but not what was written on it.
        XCTAssertEqual(shorter.pages.map(\.pdf), [0, nil, 1, nil])
        XCTAssertEqual(shorter.pages.map(\.ratio), [0.7, 0.5, 0.7, 0.5])
        note.fit(Array(repeating: 0.7, count: 5), written: [])
        XCTAssertEqual(note.pages.map(\.pdf), [0, nil, 1, 2, 3, 4])
        XCTAssertEqual(Set(note.pages.map(\.id)).count, 6)
    }

    func testDrawsTurnedPagesUpright() throws {
        let document = try XCTUnwrap(PDFDocument(url: pdf([0, 90, 180, 270])))
        let pages = PageArt.pages(document)
        XCTAssertEqual(pages.map(\.ratio), [0.5, 2, 0.5, 2])
        for page in pages {
            let image = PageArt.thumbnail(page, document, PKDrawing(), width: 400) { _ in nil }
            let wide = image.size.width, high = image.size.height
            XCTAssertLessThan(color(image, 15 / wide, 15 / high)[0], 60, "page \(page.id)")
            for corner in [(wide - 15, 15), (15, high - 15), (wide - 15, high - 15)] { XCTAssertGreaterThan(color(image, corner.0 / wide, corner.1 / high)[0], 200, "page \(page.id)") }
        }
    }

    func testPutsTheNotesInAPDF() throws {
        let document = try XCTUnwrap(PDFDocument(url: pdf([0, 90])))
        var note = Note(id: "a", title: "", pages: PageArt.pages(document))
        note.addPage(after: 1, .squared)
        note.pages[0].items = [NoteItem(text: "Typed words", frame: CGRect(x: 300, y: 200, width: 400, height: 50), size: 40)]
        let target = folder.appending(path: "result.pdf")
        try PageArt.write(note, document, to: target, drawing: { _ in line(CGPoint(x: 200, y: 100), CGPoint(x: 600, y: 100), width: 30) }) { _ in nil }
        let result = try XCTUnwrap(PDFDocument(url: target))
        XCTAssertEqual(PageArt.ratios(result).map { ($0 * 10).rounded() / 10 }, [0.5, 2, 2])
        XCTAssertEqual(result.page(at: 0)?.bounds(for: .cropBox).width, 400)
        XCTAssertTrue(result.page(at: 0)?.string?.contains("Typed words") == true)
        for page in PageArt.pages(result) {
            let image = PageArt.thumbnail(page, result, PKDrawing(), width: 768) { _ in nil }
            let found = color(image, 400 / 768, 100 / PageArt.height(page))
            XCTAssertTrue(found[0] > 180 && found[1] < 120, "page \(page.id): \(found)")
        }
    }

    func testMakesAZip() async throws {
        let source = try pdf([0])
        try store.save(Note(id: "1", title: "Week 1/2", course: "Statics", pages: [NotePage(id: 0, pdf: 0, ratio: 0.5)]), pdf: source)
        try store.save(Note(id: "2", title: "week 1/2", course: "Statics"))
        try store.save(Note(id: "3", title: "Broken", course: nil, pages: [NotePage(id: 0, pdf: 0)]))
        let one = try await NoteExport.zip(store.all(), in: store, course: "Statics")
        XCTAssertEqual(one.zip.lastPathComponent, "Statics.zip")
        XCTAssertEqual(one.count, 2)
        XCTAssertEqual(one.missing, [])
        // The names in a zip aren't compressed.
        let data = try Data(contentsOf: one.zip)
        XCTAssertEqual(data.prefix(2), Data("PK".utf8))
        XCTAssertNotNil(data.range(of: Data(" (2).pdf".utf8)))
        let all = try await NoteExport.zip(store.all(), in: store, course: nil)
        XCTAssertEqual(all.missing, ["Broken"])
        XCTAssertNotNil(try Data(contentsOf: all.zip).range(of: Data("/Statics/".utf8)))
    }

    @MainActor
    func testTheEditorSavesEachPageApart() throws {
        let shelf = NoteShelf(store: store), file = try pdf([0, 0])
        let editor = NoteEditor(OpenNote(id: "a", title: "Slides", course: "Statics", file: file), shelf: shelf)
        editor.layout(CGSize(width: 1000, height: 800))
        editor.save()
        XCTAssertEqual(shelf.all, [], "Opening a file doesn't make it a note")
        // The second page starts below the first, which is 384 high.
        var both = line(CGPoint(x: 100, y: 100), CGPoint(x: 300, y: 100))
        both.append(line(CGPoint(x: 100, y: 500), CGPoint(x: 300, y: 500)))
        editor.canvas.drawing = both
        editor.canvasViewDrawingDidChange(editor.canvas)
        editor.save()
        XCTAssertEqual(shelf.all.map(\.course), ["Statics"])
        XCTAssertEqual(store.drawing("a", page: 0).bounds.midY, 100, accuracy: 3)
        XCTAssertEqual(store.drawing("a", page: 1).bounds.midY, 100, accuracy: 3)
        // A page in between moves the ink of the pages after it.
        editor.addPage(.lined)
        editor.close()
        let again = NoteEditor(OpenNote(id: "a", file: file), shelf: shelf)
        XCTAssertNil(again.newer)
        XCTAssertEqual(again.note.pages.map(\.pdf), [0, nil, 1])
        XCTAssertEqual(again.canvas.drawing.strokes.map { ($0.renderBounds.midY / 10).rounded() }, [10, 150])
        XCTAssertNotNil(NoteEditor(OpenNote(id: "a", file: try pdf([0], "newer.pdf")), shelf: shelf).newer)
    }

    @MainActor
    func testMakesNotesOfPDFs() throws {
        let shelf = NoteShelf(store: store), text = folder.appending(path: "no.pdf")
        try Data("text".utf8).write(to: text)
        XCTAssertEqual(shelf.add([try pdf([0, 90], "Statics_261229_152000.pdf"), text], course: "Statics").map(\.title), ["Statics"])
        XCTAssertEqual(shelf.all.map(\.pages.count), [2])
    }

    func testHoldsOnToOldCourses() {
        let kept = Kept(folder: folder.appending(path: "kept"), spare: 0) { 10 }
        func course(_ id: String) -> Course { Course(id: id, name: "Course \(id)", code: "", community: false, lastOpened: nil) }
        func file(_ link: String) throws {
            let file = folder.appending(path: "x.pdf")
            try Data("123".utf8).write(to: file)
            // Too large for a quarter of so little space.
            _ = Kept(folder: kept.folder, spare: 0).keep(link, file: file)
        }
        let old = OldCourses(kept: kept)
        old.remember([course("1"), course("2")])
        XCTAssertEqual(old.without([course("2")]).map(\.id), ["1"])
        XCTAssertNoThrow(try file("a"))
        XCTAssertNoThrow(try file("b"))
        kept.hold("1", ["a"])
        kept.makeRoom()
        XCTAssertNotNil(kept.file("a"))
        XCTAssertNil(kept.file("b"))
        // Toledo has it again.
        old.remember([course("1")])
        XCTAssertFalse(kept.holds("1"))
        old.forget("2")
        XCTAssertEqual(old.without([course("1")]), [])
    }
}
