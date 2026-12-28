import AVFoundation
import XCTest
@testable import Industria

/// The made-up pages have the structure of KU Leuven's archive. The same tests as in ArchiveTest.kt.
final class ArchiveTests: XCTestCase {
    private var folder: URL!
    private var kept: Kept { Kept(folder: folder.appending(path: "kept"), spare: 0) { 1_000_000_000 } }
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
        (Stub.answers, Stub.asked, ToledoSaver.times) = ([:], [], [:])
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
        XCTAssertEqual(recording.url, "https://cdnapisec.kaltura.com/p/2375821/embedPlaykitJs/uiconf_id/50977782?iframeembed=true&entry_id=1_example")
        XCTAssertTrue(recording.html.contains("Lectures / Week 1"))
        // It plays in the app's own player.
        XCTAssertEqual(Archive.recording(try XCTUnwrap(URL(string: recording.url!))), "1_example")
        XCTAssertNil(Archive.recording(URL(string: "https://www.example.com/1_example")!))
        XCTAssertEqual(Archive.streams("1_example").last?.absoluteString, "https://cdnapisec.kaltura.com/p/2375821/sp/237582100/playManifest/entryId/1_example/format/url/protocol/https/a.mp4")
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

    func testOpensACourseWithoutTabs() async throws {
        let archive = Archive(cookies: { _ in "session=1" }, kept: kept, configuration: configuration)
        let tabs = try page("archive-course")
        /// The page with only what is in the tab `id`.
        func only(_ id: String) throws -> Stub.Answer {
            let start = try XCTUnwrap(tabs.range(of: "<section class=\"portal-tabpanel\" id=\"\(id)\"")?.lowerBound)
            let tab = tabs[start...], end = try XCTUnwrap(tab.range(of: "</section>")).lowerBound
            let tree = tab[try XCTUnwrap(tab.range(of: "<div class=\"portal-tree\">")).lowerBound..<end]
            return .json("<div class=\"portal-course-list\"></div><section class=\"portal-panel\"><div class=\"portal-viewer-toolbar\"></div>\(tree)</section>")
        }
        Stub.answers["/courses/A"] = try only("panel-course-materials")
        let top = try await archive.contents("archive A")
        XCTAssertEqual(top.map(\.title), ["Slides", "Practical information"])
        let files = try await archive.attachments("archive A", top[0].id)
        XCTAssertEqual(files.map(\.name), ["overview.pdf"])
        Stub.answers["/courses/B"] = try only("panel-kaltura")
        let recordings = try await archive.contents("archive B")
        XCTAssertEqual(recordings.count, 1)
        let lecture = try await archive.contents("archive B", folder: "recordings")
        XCTAssertEqual(lecture.map(\.title), ["First lecture (07:49)"])
    }

    func testAsksABusyPageOnce() async throws {
        let archive = Archive(cookies: { _ in "session=1" }, kept: kept, configuration: configuration)
        Stub.answers["/"] = .json(try page("archive-courses"))
        _ = try await archive.courses()
        let texts = try FileManager.default.contentsOfDirectory(at: folder.appending(path: "kept/texts"), includingPropertiesForKeys: nil)
        for text in texts { try FileManager.default.setAttributes([.modificationDate: Date(timeIntervalSinceNow: -7200)], ofItemAtPath: text.path) }
        Stub.answers["/"] = Stub.Answer(status: 503, body: "")
        Stub.asked = []
        for _ in 1...3 {
            let courses = try await archive.courses()
            XCTAssertEqual(courses.count, 2)
        }
        XCTAssertEqual(Stub.asked, ["/"])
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

    /// The player notices when a video is ready, and when there's nothing to play.
    @MainActor
    func testVideoStarts() async {
        let example = AVPlayerItem(url: URL(string: "https://devstreaming-cdn.apple.com/videos/streaming/examples/bipbop_16x9/bipbop_16x9_variant.m3u8")!)
        let player = AVPlayer(playerItem: example)
        let starts = await VideoView.starts(example, within: 60)
        XCTAssertTrue(starts, "\(example.status.rawValue) \(String(describing: example.error))")
        let nothing = AVPlayerItem(url: URL(fileURLWithPath: "/nothing.mp4"))
        player.replaceCurrentItem(with: nothing)
        let failed = await VideoView.starts(nothing, within: 30)
        XCTAssertFalse(failed)
        XCTAssertEqual(nothing.status, .failed)
    }

    func testGoesOnWhereTheStudentStopped() {
        defer { Watched.clear() }
        let lecture = URL(string: "https://www.example.com/1")!, other = URL(string: "https://www.example.com/2")!
        Watched.stopped(lecture, at: 1800, of: 5400)
        XCTAssertEqual(Watched.position(lecture), 1800)
        // Without a length, it hasn't loaded yet.
        Watched.stopped(lecture, at: 0, of: .nan)
        XCTAssertEqual(Watched.position(lecture), 1800)
        Watched.stopped(lecture, at: 5350, of: 5400)
        XCTAssertEqual(Watched.position(lecture), 0)
        Watched.stopped(other, at: 5, of: 5400)
        XCTAssertEqual(Watched.position(other), 0)
        Watched.speed = 1.5
        Watched.clear()
        XCTAssertEqual(Watched.speed, 1)
    }

    func testFindsAVideoWithoutDownloadingIt() async throws {
        let toledo = Toledo(cookies: { _ in "session=1" }, configuration: configuration, kept: kept)
        let downloads = folder.appending(path: "downloads"), link = URL(string: Toledo.site + "/1")!
        Stub.answers["/1"] = Stub.Answer(status: 302, headers: ["Location": "/film"], body: "")
        Stub.answers["/film"] = Stub.Answer(headers: ["Content-Type": "video/mp4"], body: "film")
        do {
            _ = try await toledo.download(link, to: downloads, videos: false)
            XCTFail("It's a video")
        } catch { XCTAssertTrue(error is IsVideo, "\(error)") }
        XCTAssertFalse(FileManager.default.fileExists(atPath: downloads.path))
        let found = try await toledo.find(link)
        XCTAssertEqual(found.url.absoluteString, Toledo.site + "/film")
    }

    func testSavesAWholeCourseExceptItsVideos() async throws {
        func items(_ all: String...) -> Stub.Answer { .json("{\"results\":[\(all.joined(separator: ","))]}") }
        func item(_ id: String, _ kind: String, _ body: String = "") -> String {
            #"{"id":"\#(id)","title":"\#(id)","modified":"2026-01-01T10:00:00.000Z","body":"\#(body)","contentHandler":{"id":"resource/\#(kind)"}}"#
        }
        let course = "\(api)/v1/courses/_1_1", file = "\(course)/contents/d/attachments/1/download"
        Stub.answers = [
            "\(api)/v1/users/me": .json(#"{"id":"_9_1"}"#),
            "\(api)/v1/users/_9_1/courses?expand=course&limit=100": items(#"{"course":{"id":"_1_1","name":"A","courseId":"A"}}"#),
            // Toledo refuses what is in the second folder.
            "\(course)/contents?limit=100": items(item("f", "x-bb-folder"), item("closed", "x-bb-folder")),
            "\(course)/contents/f/children?limit=100": items(item("d", "x-bb-document", "<a href='https://example.org/x.pdf'>x</a>")),
            "\(course)/contents/d/attachments": items(#"{"id":"1","fileName":"week 1.pdf"}"#, #"{"id":"2","fileName":"film.mp4"}"#),
            file: Stub.Answer(status: 503, body: ""),
        ]
        let toledo = Toledo(cookies: { _ in "session=1" }, configuration: configuration, kept: kept)
        let saver = ToledoSaver(toledo: toledo, archive: Archive(cookies: { _ in nil }, kept: kept, configuration: configuration), kept: kept,
                                folder: folder.appending(path: "saving"), pause: .zero)
        do {
            try await saver.saveAll()
            XCTFail("Toledo is down")
        } catch { XCTAssertTrue(error is ToledoRefused, "\(error)") }
        Stub.answers[file] = .json("file")
        let now = Date()
        try await saver.saveAll(now: now)
        XCTAssertEqual(kept.file(Toledo.site + file)?.lastPathComponent, "week 1.pdf")
        XCTAssertFalse(Stub.asked.contains { $0.contains("/2/download") || $0.contains("x.pdf") })
        // Not again on the same day, and the next day only what changed.
        Stub.asked = []
        try await saver.saveAll(now: now.addingTimeInterval(3600))
        XCTAssertFalse(Stub.asked.contains { $0.contains("contents") })
        try await saver.saveAll(now: now.addingTimeInterval(25 * 3600))
        XCTAssertTrue(Stub.asked.contains { $0.contains("contents") })
        XCTAssertFalse(Stub.asked.contains { $0.contains("/download") })

        // The student wants the videos too.
        let film = "\(course)/contents/d/attachments/2/download"
        Stub.answers[film] = .json("film")
        func videoSaver(_ kept: Kept) -> ToledoSaver {
            ToledoSaver(toledo: Toledo(cookies: { _ in "session=1" }, configuration: configuration, kept: kept),
                        archive: Archive(cookies: { _ in nil }, kept: kept, configuration: configuration), kept: kept,
                        folder: folder.appending(path: "saving"), pause: .zero)
        }
        let withVideos = Kept(folder: folder.appending(path: "videos"), spare: 0, videos: { true })
        // The test files are small, but it wants more room than this has.
        do {
            try await videoSaver(withVideos).saveAll(videos: true)
            XCTFail("There's no room")
        } catch { XCTAssertTrue(error is NoRoom, "\(error)") }
        let large = Kept(folder: folder.appending(path: "videos"), spare: 0, videos: { true }) { 200_000_000 }
        try await videoSaver(large).saveAll(videos: true)
        XCTAssertEqual(large.file(Toledo.site + film)?.lastPathComponent, "film.mp4")
        // The rest is saved apart.
        XCTAssertNil(large.file(Toledo.site + file))
        large.removeVideos()
        XCTAssertNil(large.file(Toledo.site + film))
        // This one is too large, and doesn't stop the rest.
        Stub.answers[film] = Stub.Answer(headers: ["Content-Length": "60000000"], body: "film")
        let first = try await toledo.courses("_9_1")[0]
        var fits = try await videoSaver(large).save(first, userId: nil, videos: true)
        XCTAssertFalse(fits)
        fits = try await videoSaver(large).save(first, userId: nil)
        XCTAssertTrue(fits)
    }

    func testSavesACourseFromTheArchiveAndStopsWithoutRoom() async throws {
        Stub.answers["/courses/ULTRA-C100-B-2627"] = .json(try page("archive-course"))
        for number in 1...9 { Stub.answers["/courses/ULTRA-C100-B-2627/files/xid-\(number)_1"] = .json("file") }
        let course = try Archive.courses(page("archive-courses"))[0]
        func saver(_ kept: Kept) -> ToledoSaver {
            ToledoSaver(toledo: Toledo(cookies: { _ in "session=1" }, configuration: configuration, kept: kept),
                        archive: Archive(cookies: { _ in "session=1" }, kept: kept, configuration: configuration),
                        kept: kept, folder: folder.appending(path: "saving"), pause: .zero)
        }
        let fits = try await saver(kept).save(course, userId: nil)
        XCTAssertTrue(fits)
        XCTAssertEqual(kept.file(Archive.site + "/courses/ULTRA-C100-B-2627/files/xid-1_1")?.lastPathComponent, "overview.pdf")
        do {
            _ = try await saver(Kept(folder: folder.appending(path: "full"), spare: 0) { 1000 }).save(course, userId: nil)
            XCTFail("There's no room")
        } catch { XCTAssertTrue(error is NoRoom, "\(error)") }
    }

    func testRemovesTheFilesThatWereNotOpenedForTheLongestTime() throws {
        let small = Kept(folder: folder.appending(path: "small"), spare: 0) { 1000 }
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
