import XCTest
@testable import Industria

/// The made-up pages have the structure of KU Leuven's archive. The same tests as in ArchiveTest.kt.
final class ArchiveTests: XCTestCase {
    private var folder: URL!
    private var kept: Kept { Kept(folder: folder.appending(path: "kept")) }
    private let api = "/learn/api/public"

    private var configuration: URLSessionConfiguration {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.protocolClasses = [Stub.self]
        return configuration
    }

    private func page(_ name: String) throws -> String {
        try String(contentsOf: XCTUnwrap(Bundle(for: Self.self).url(forResource: name, withExtension: "html")), encoding: .utf8)
    }

    override func setUp() {
        Stub.answers = [:]
        folder = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString)
    }

    override func tearDown() { try? FileManager.default.removeItem(at: folder) }

    func testReadsTheCoursesWithCommunitiesLast() throws {
        let courses = try Archive.courses(page("archive-courses"))
        XCTAssertEqual(courses.map(\.name), ["Example & course A", "Example community"])
        XCTAssertEqual(courses[0].code, "ULTRA-C100-B-2627")
        XCTAssertTrue(courses.allSatisfy { Archive.has($0.id) })
        XCTAssertEqual(Archive.link(courses[0].id), Archive.site + "/courses/ULTRA-C100-B-2627")
    }

    func testReadsFoldersFilesAndRecordings() throws {
        let html = try page("archive-course")
        let top = try Archive.contents(html, folder: nil)
        XCTAssertEqual(top.dropLast().map(\.title), ["Slides", "Practical information"])
        XCTAssertEqual(top.dropLast().map(\.kind), [.folder, .document])
        let slides = try Archive.contents(html, folder: top[0].id)
        XCTAssertEqual(slides.map(\.title), ["Slides", "Week 1", "Week 2"])
        XCTAssertEqual(slides.map(\.kind), [.file, .document, .folder])
        XCTAssertEqual(try Archive.attachments(html, slides[0].id).map(\.name), ["overview.pdf"])
        let file = try XCTUnwrap(Archive.attachments(html, slides[1].id).first)
        XCTAssertEqual(file.name, "week 1.pdf")
        XCTAssertEqual(file.id, Archive.site + "/courses/ULTRA-C100-B-2627/files/xid-2_1")
        XCTAssertTrue(Archive.isFile(URL(string: file.id)!))
        let exercises = try XCTUnwrap(Archive.contents(html, folder: slides[2].id).first)
        XCTAssertEqual(try Archive.attachments(html, exercises.id).map(\.name), ["film.MOV"])
        XCTAssertEqual(try Archive.attachments(html, top[1].id), [])
        let recording = try XCTUnwrap(Archive.contents(html, folder: top[2].id).first)
        XCTAssertEqual(recording.title, "First lecture (07:49)")
        XCTAssertEqual(recording.url, "https://kaltura.kuleuven.be/media/t/1_example")
        XCTAssertTrue(recording.html.contains("Lectures / Week 1"))
    }

    func testKeepsThePagesOfTheBusySite() async throws {
        let archive = Archive(cookies: { _ in "session=1" }, kept: kept, configuration: configuration)
        Stub.answers["/"] = .json(try page("archive-courses"))
        var courses = try await archive.courses()
        XCTAssertEqual(courses.count, 2)
        // It doesn't ask again within the hour.
        Stub.answers["/"] = Stub.Answer(status: 503, body: "")
        courses = try await archive.courses()
        XCTAssertEqual(courses.count, 2)
        // This course isn't ready.
        Stub.answers["/courses/ULTRA-C100-B-2627"] = .json(try page("archive-courses"))
        do {
            _ = try await archive.contents("archive ULTRA-C100-B-2627")
            XCTFail("It isn't ready")
        } catch { XCTAssertTrue(error is SiteBusy, "\(error)") }
        Stub.answers["/courses/ULTRA-C100-B-2627"] = .json(try page("archive-course"))
        let contents = try await archive.contents("archive ULTRA-C100-B-2627")
        XCTAssertEqual(contents.count, 3)
    }

    func testSeesThatTheStudentIsNotLoggedIn() async throws {
        let archive = Archive(cookies: { _ in "session=1" }, kept: kept, configuration: configuration)
        for answer in [Stub.Answer(status: 302, headers: ["Location": "https://idp.kuleuven.be/idp/"], body: ""), .json("<form>Log in</form>")] {
            Stub.answers["/"] = answer
            do {
                _ = try await archive.courses()
                XCTFail("Not logged in")
            } catch { XCTAssertTrue(error is NotSignedIn, "\(error)") }
        }
        // A login page is never saved as a file.
        Stub.answers["/file"] = Stub.Answer(status: 302, headers: ["Location": "https://idp.kuleuven.be/idp/"], body: "")
        do {
            _ = try await Toledo(cookies: { _ in "session=1" }, configuration: configuration).download(URL(string: Archive.site + "/file")!, to: folder)
            XCTFail("Not logged in")
        } catch { XCTAssertTrue(error is NotSignedIn, "\(error)") }
    }

    func testKeepsAnswersAndFilesButNotVideos() async throws {
        let online = Toledo(cookies: { _ in "session=1" }, configuration: configuration, kept: kept)
        let offline = Toledo(cookies: { _ in nil }, configuration: configuration, kept: kept, offline: true)
        Stub.answers["\(api)/v1/users/me"] = .json(#"{"id":"_9_1"}"#)
        var id = try? await offline.userId()
        XCTAssertNil(id)
        _ = try await online.userId()
        id = try await offline.userId()
        XCTAssertEqual(id, "_9_1")
        XCTAssertNotNil(offline.keptAt)

        let downloads = folder.appending(path: "downloads"), link = URL(string: Toledo.site + "/1")!
        Stub.answers["/1"] = .json("slides")
        let file = try await online.download(link, to: downloads, name: "week 1.pdf")
        XCTAssertEqual(file.lastPathComponent, "week 1.pdf")
        var again = try await offline.download(link, to: downloads)
        XCTAssertEqual(try String(contentsOf: again, encoding: .utf8), "slides")
        // The newest version takes its place, and stays when the next download fails.
        Stub.answers["/1"] = .json("new slides")
        _ = try await online.download(link, to: downloads, name: "week 1b.pdf")
        Stub.answers["/1"] = Stub.Answer(status: 503, body: "")
        again = try await online.download(link, to: downloads, name: "week 1b.pdf")
        XCTAssertEqual(try String(contentsOf: again, encoding: .utf8), "new slides")

        let film = URL(string: Toledo.site + "/2")!
        Stub.answers["/2"] = .json("film")
        _ = try await online.download(film, to: downloads, name: "film.MOV")
        let keptFilm = try? await offline.download(film, to: downloads)
        XCTAssertNil(keptFilm)
        kept.clear()
        id = try? await offline.userId()
        XCTAssertNil(id)
    }

    func testRemovesTheFilesThatWereNotOpenedForTheLongestTime() throws {
        let small = Kept(folder: folder.appending(path: "small"), limit: 1000)
        let files = try (1...5).map { number -> URL in
            let place = folder.appending(path: "f\(number)")
            try FileManager.default.createDirectory(at: place, withIntermediateDirectories: true)
            let file = place.appending(path: "\(number).pdf")
            try Data(count: 240).write(to: file)
            let kept = small.keep("https://example.org/\(number)", file: file)
            try FileManager.default.setAttributes([.modificationDate: Date(timeIntervalSince1970: Double(number))], ofItemAtPath: kept.deletingLastPathComponent().path)
            return kept
        }
        XCTAssertEqual(files.map { FileManager.default.fileExists(atPath: $0.path) }, [false, true, true, true, true])
    }
}
