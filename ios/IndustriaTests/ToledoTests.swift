import WebKit
import XCTest
@testable import Industria

/// Answers follow Blackboard's published REST API description, as in ToledoTest.kt.
final class ToledoTests: XCTestCase {
    private let course = Course(id: "_1_1", name: "Dynamics", code: "T1", community: false, lastOpened: nil)
    private let api = "/learn/api/public"

    private func toledo(cookie: String? = "session=1") -> Toledo {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.protocolClasses = [Stub.self]
        return Toledo(cookies: { _ in cookie }, configuration: configuration)
    }

    override func setUp() { Stub.answers = [:] }

    func testListsOpenCoursesFromEveryPage() async throws {
        Stub.answers["\(api)/v1/users/_9_1/courses?expand=course&limit=100"] = .json("""
        {"results":[{"lastAccessed":"2026-12-01T10:00:00.000Z","course":{"id":"_1_1","name":"Dynamics","organization":false}},
        {"course":{"id":"_2_1","name":"Closed","availability":{"available":"No"}}}],
        "paging":{"nextPage":"/learn/api/public/v1/users/_9_1/courses?offset=100"}}
        """)
        Stub.answers["\(api)/v1/users/_9_1/courses?offset=100"] = .json("""
        {"results":[{"lastAccessed":"2026-12-20T10:00:00.000Z","course":{"id":"_3_1","name":"Students","organization":true}}]}
        """)
        let courses = try await toledo().courses("_9_1")
        XCTAssertEqual(courses.map(\.name), ["Students", "Dynamics"])
        XCTAssertEqual(courses.map(\.community), [true, false])
    }

    func testTellsContentApart() async throws {
        let handlers = ["x-bb-folder", "x-bb-file", "x-bb-externallink", "x-bb-asmt-test-link", "x-bb-document", "x-bb-blti-link"]
        let items = handlers.enumerated().map { #"{"id":"_\#($0)_1","title":"T","contentHandler":{"id":"resource/\#($1)"}}"# }
        Stub.answers["\(api)/v1/courses/_1_1/contents?limit=100"] = .json("{\"results\":[\(items.joined(separator: ","))]}")
        let kinds = try await toledo().contents("_1_1").map(\.kind)
        XCTAssertEqual(kinds, [.folder, .file, .link, .task, .document, .other])
    }

    func testFindsLessonRecordings() async throws {
        Stub.answers["\(api)/v1/courses/_1_1/contents?limit=100"] = .json("""
        {"results":[
        {"id":"_1_1","title":"Kaltura Media Gallery","contentHandler":{"id":"resource/x-bb-bltiplacement-KalturaMediaGalleryCourseContent"}},
        {"id":"_2_1","title":"Media Gallery","contentHandler":{"id":"resource/x-bb-blti-link","url":"https://example.org/hosted/index/course-gallery"}},
        {"id":"_3_1","title":"Example lesson","contentHandler":{"id":"resource/x-bb-blti-link","url":"https://kaltura-kaf.edu.kuleuven.cloud/browseandembed/index/media/entryid/1_example0/showDescription/false"}},
        {"id":"_4_1","title":"Media Gallery rules","contentHandler":{"id":"resource/x-bb-document"}}]}
        """)
        let items = try await toledo().contents("_1_1")
        XCTAssertEqual(items.map(\.kind), [.recordings, .recordings, .link, .document])
        XCTAssertEqual(items.map(\.title), ["Lesson recordings", "Media Gallery", "Example lesson", "Media Gallery rules"])
        XCTAssertEqual(items[2].url, Archive.playerPage + "1_example0")

        let found = #"{"items":[{"id":"1_example0","title":"Lesson 1","length":"01:25:30"},{"id":"0_example1","title":"","length":""}],"more":true}"#
        let recordings = try XCTUnwrap(Gallery.answer(Data(found.utf8))).recordings
        XCTAssertEqual(recordings.map(\.title), ["Lesson 1", "Lesson recording"])
        XCTAssertEqual(recordings.map(\.length), ["1:25:30", nil])
        XCTAssertEqual(recordings.last?.url, Archive.playerPage + "0_example1")
        XCTAssertNil(Gallery.answer(Data("null".utf8)))
    }

    /// The script that both apps use, on a made-up page.
    @MainActor
    func testReadsTheGalleryPage() async throws {
        func row(_ id: String, _ title: String, _ length: String) -> String {
            "<li class='galleryItem'><a href='/media/t/\(id)/123'><img alt=''><span>\(length)</span></a><div class='thumb_name_content_link'><a href='/media/t/\(id)/123'> \(title) </a></div></li>"
        }
        let view = WKWebView(frame: CGRect(x: 0, y: 0, width: 390, height: 844))
        let html = "<ul>\(row("1_example0", "Lesson 1", "01:25:30"))\(row("1_example1", "Lesson 2", "58:12"))\(row("1_example0", "Lesson 1", "01:25:30"))</ul><p id='end'></p>"
        view.loadHTMLString(html, baseURL: nil)
        let script = try String(contentsOf: XCTUnwrap(Bundle.main.url(forResource: "gallery", withExtension: "js")), encoding: .utf8)
        var recordings: [ContentItem] = []
        for _ in 0..<20 where recordings.isEmpty {
            try await Task.sleep(for: .seconds(1))
            if let text = try? await view.evaluateJavaScript(script) as? String { recordings = Gallery.answer(Data(text.utf8))?.recordings ?? [] }
        }
        XCTAssertEqual(recordings.map(\.title), ["Lesson 1", "Lesson 2"])
        XCTAssertEqual(recordings.map(\.length), ["1:25:30", "58:12"])
    }

    func testMatchesGradesToTheirColumns() async throws {
        Stub.answers["\(api)/v2/courses/_1_1/gradebook/columns?limit=100"] = .json("""
        {"results":[{"id":"_5_1","name":"Lab","score":{"possible":20}},{"id":"_6_1","name":"Exam","score":{"possible":20}},
        {"id":"_7_1","name":"Attendance","score":{"possible":0}}]}
        """)
        Stub.answers["\(api)/v2/courses/_1_1/gradebook/users/_9_1?limit=100"] = .json("""
        {"results":[{"columnId":"_5_1","displayGrade":{"score":14.5}},{"columnId":"_7_1","text":"Pass"}]}
        """)
        let grades = try await toledo().grades("_1_1", "_9_1")
        XCTAssertEqual(grades.map(\.score), ["14.5 / 20", nil, "Pass"])
    }

    func testShowsDeadlinesWhenTheyAreDue() async throws {
        Stub.answers["\(api)/v1/calendars/items?since=2027-02-01T00:00:00Z&until=2027-05-17T00:00:00Z&limit=200"] = .json("""
        {"results":[{"type":"GradebookColumn","title":"Report","calendarName":"Dynamics",
        "start":"2027-02-16T10:00:00.000Z","end":"2027-02-16T22:59:00.000Z"}]}
        """)
        let entries = try await toledo().calendar(from: leuvenDate(2027, 2, 1, 1)!)
        XCTAssertEqual(entries.first?.start, leuvenDate(2027, 2, 16, 23, 59))
        XCTAssertEqual(entries.first?.location, "Dynamics")
    }

    func testDownloadsThroughARedirect() async throws {
        let toledo = toledo()
        let url = toledo.attachmentURL("_1_1", "_2_1", "_3_1")!
        Stub.answers[url.path] = Stub.Answer(status: 302, headers: ["Location": "/file"], body: "")
        Stub.answers["/file"] = .json("content")
        let folder = FileManager.default.temporaryDirectory.appending(path: "toledo-test")
        let transfer = Transfer()
        let file = try await toledo.download(url, to: folder, name: "../week 1.pdf", transfer: transfer)
        XCTAssertEqual(transfer.bytes, 7)
        XCTAssertEqual(try String(contentsOf: file, encoding: .utf8), "content")
        XCTAssertEqual(file.lastPathComponent, ".._week 1.pdf")
    }

    /// The PDF of Toledo's viewer, or the presentation when there is none.
    func testOpensPresentationsAsPDF() async throws {
        let toledo = toledo()
        let folder = FileManager.default.temporaryDirectory.appending(path: "slides-test")
        let url = toledo.attachmentURL("_1_1", "_8_1", "_7_1")!
        let render = "?locale=en_GB&isInlineRender=true&xythos-download=true&render=inline"
        let viewer = "/ui/1/index.html?&hash=h1&tenantId=t1&status=converting&originalUrl=https%3A%2F%2Fx.example%2F1%3Fa%3Db"
        Stub.answers[url.path] = .json("pptx")
        var file = try await toledo.download(url, to: folder, name: "Week 1.2.pptx")
        XCTAssertEqual(file.lastPathComponent, "Week 1.2.pptx")

        Stub.answers["/learn/api/v1/courses/_1_1/contents/_8_1"] = .json(#"{"contentDetail":{"resource/x-bb-file":{"file":{"permanentUrl":"/bbcswebdav/pid-5/xid-7"}}}}"#)
        for path in ["/bbcswebdav/pid-5/xid-7", "/bbcswebdav/pid-6/xid-8"] {
            Stub.answers[path + render] = Stub.Answer(status: 302, headers: ["Location": viewer], body: "")
        }
        Stub.answers[viewer] = .json("<html></html>")
        Stub.answers["/api/v1/tenants/t1/documents/h1?url=https%3A%2F%2Fx.example%2F1%3Fa%3Db"] = .json(#"{"status":"converting","urls":{"poll":"/poll/1"}}"#)
        Stub.answers["/poll/1"] = .json(#"{"status":"done","urls":{"pdf":"https://files.example/converted.pdf"}}"#)
        Stub.answers["/converted.pdf"] = .json("%PDF slides")
        file = try await toledo.download(url, to: folder, name: "Week 1.2.pptx")
        XCTAssertEqual(file.lastPathComponent, "Week 1.2.pdf")
        XCTAssertEqual(try String(contentsOf: file, encoding: .utf8), "%PDF slides")

        // A link in a text, where only the site knows the name.
        Stub.answers["/bbcswebdav/pid-6/xid-8?key=1"] = Stub.Answer(headers: ["Content-Disposition": "attachment; filename=\"Old.PPT\""], body: "ppt")
        file = try await toledo.download(URL(string: Toledo.site + "/bbcswebdav/pid-6/xid-8?key=1")!, to: folder)
        XCTAssertEqual(file.lastPathComponent, "Old.pdf")

        Stub.answers["/poll/1"] = .json(#"{"status":"failed"}"#)
        file = try await toledo.download(url, to: folder, name: "Week 1.2.pptx")
        XCTAssertEqual(try String(contentsOf: file, encoding: .utf8), "pptx")
    }

    func testSaysWhenTheLoginHasEnded() async {
        do {
            _ = try await toledo(cookie: nil).userId()
            XCTFail("Should not be signed in")
        } catch { XCTAssertTrue(error is NotSignedIn) }
    }

    func testReadsThisYearsCoursesAndUpdatesFromTheStartPage() async throws {
        Stub.answers["/portal/api/enrollments"] = .json("""
        [{"title":"Dynamics","learningUnitId":"U1","academicYear":2627,"available":true,"favorite":false,"type":"bcourse"},
         {"title":"Students","learningUnitId":"U2","academicYear":0,"available":true,"favorite":true,"type":"community"},
         {"title":"Statics","learningUnitId":"U3","academicYear":"2526","available":true,"type":"bcourse"},
         {"title":"Closed","learningUnitId":"U4","academicYear":2627,"available":false,"type":"bcourse"}]
        """)
        Stub.answers["/portal/api/events"] = .json("""
        [{"id":1,"title":"Old","source":"Dynamics","date":1700000000000,"dismissed":false},
         {"id":2,"title":"New slides","source":"Dynamics","sourceId":"U1","subType":"content","date":1800000000000,"dismissed":false},
         {"id":3,"title":"Gone","source":"Dynamics","date":1800000000001,"dismissed":true}]
        """)
        Stub.answers["/portal/api/emails/unread"] = .json(#"{"origin":"x","value":4}"#)
        let portal = try await toledo().portal()
        XCTAssertEqual(portal.unreadMail, 4)
        XCTAssertEqual(portal.updates.map(\.kind), [.content, .other])
        XCTAssertEqual(portal.updates.first?.courseCode, portal.courses.last?.code)
        XCTAssertEqual(portal.courses.map(\.name), ["Students", "Dynamics"])
        XCTAssertEqual(portal.courses.map(\.community), [true, false])
        XCTAssertEqual(portal.updates.map(\.title), ["New slides", "Old"])
        XCTAssertEqual(portal.updates.first?.posted, Date(timeIntervalSince1970: 1_800_000_000))
    }

    func testALoginPageInsteadOfTheStartPagesDataMeansNotLoggedIn() async {
        Stub.answers["/portal/api/enrollments"] = .json("<!DOCTYPE html><html></html>")
        do {
            _ = try await toledo().portal()
            XCTFail("Not logged in")
        } catch { XCTAssertTrue(error is NotSignedIn, "\(error)") }
    }

    func testSaysWhenToledoIsDown() async {
        Stub.answers["/learn/api/public/v1/users/me"] = Stub.Answer(status: 503, headers: [:], body: "<html></html>")
        do {
            _ = try await toledo().userId()
            XCTFail("Toledo is down")
        } catch { XCTAssertEqual((error as? ToledoRefused)?.down, true, "\(error)") }
    }

    func testRealSitesAnswerAsExpected() async throws {
        do {
            _ = try await Toledo(cookies: { _ in nil }).userId()
            XCTFail("Should not be signed in")
        } catch { XCTAssertTrue(error is NotSignedIn || (error as? ToledoRefused)?.down == true, "\(error)") } // Toledo is down now and then.
        let (day, menu) = try await Alma.nextMenu("groep-t", from: Date()) ?? (Date(), [])
        print("LIVE alma \(day.short), \(menu.count) dishes, first: \(String(describing: menu.first))")
    }

    func testReadsAnAlmaMenu() throws {
        let dish = try XCTUnwrap(Alma.parse("""
        <div class="text-custom-title" id="1">Warm buffet (6)</div><div class="js-menu" id="2">
        <picture><source srcset="/files/a.webp 375w"></picture><h4>Lasagne</h4>
        <div class="js-price" data-type="kul"><span>€6<span> <span>.15</span></span></span></div>
        <div class="absolute"><img alt="Vegan" src="/files/vegan-label-EN-NL.png"><img alt="Laag" src="/files/B-Laag.png"></div></div>
        """).first)
        XCTAssertEqual(dish, Dish(name: "Lasagne", category: "Warm buffet", prices: ["€6.15"], labels: ["Vegan"],
                                  imageURL: URL(string: "https://www.alma.be/files/a.webp")))
    }

    func testReadsTeachersText() {
        let text = teacherText("""
        <p>Bring your <b>lab coat</b>.</p>
        <ul><li>One</li><li>Two</li></ul><a href="/bbcswebdav/x" data-bbfile='{"linkName":"week 2.pdf"}'></a><script>x</script>
        """)
        XCTAssertEqual(String(text.characters), "Bring your lab coat.\n\n• One\n• Two\n\nweek 2.pdf")
        XCTAssertEqual(text.runs.compactMap(\.link), [URL(string: "https://ultra.edu.kuleuven.cloud/bbcswebdav/x")])
    }

    func testEveryKringSongHasAnAddress() {
        for song in KringSong.all { XCTAssertTrue(InAppWeb.handles(URL(string: song.url)!), song.kring) }
    }

    func testCutsTeachersTextIntoBlocks() {
        let page = Toledo.pageURL("_1_1", "_2_1")
        let html = #"""
            <h4>Week 1</h4><div><p><em>This material is for personal use only.</em></p></div><p> </p>
            <div><a href="/bbcswebdav/a" data-bbfile='{"linkName":"slides.pdf"}'></a><br><a href="#" data-bbfile='{"resourceUrl":"/bbcswebdav/b"}'>notes.zip</a></div>
            <p>Read <a href="https://example.org/">this</a> first.</p>
            <p><a href="#" data-bbtype="embedded-app" data-bbfile='{"displayName":"Example clip"}'></a></p>
            <p><iframe title="Example lesson" src="https://kaltura-kaf.edu.kuleuven.cloud/browseandembed/index/media/entryid/1_example0/showDescription/false"></iframe></p>
            """#
        let blocks = teacherBlocks(html, page: page).map { block in
            switch block {
            case .text(let text): return "text " + String(text.characters)
            case .heading(let text): return "heading " + String(text.characters)
            case .notice(let text): return "notice " + String(text.characters)
            case .file(let name, let url, let video): return "\(video ? "video" : "file") \(name) \(url.absoluteString)"
            }
        }
        XCTAssertEqual(blocks, [
            "heading Week 1", "notice This material is for personal use only.",
            "file slides.pdf \(Toledo.site)/bbcswebdav/a", "file notes.zip \(Toledo.site)/bbcswebdav/b",
            "text Read this first.", "video Watch the video: Example clip \(page)", "video Example lesson \(Archive.playerPage)1_example0",
        ])
    }

    @MainActor func testKnowsLoginPages() {
        func url(_ text: String) -> URL { URL(string: text)! }
        let login = url(Toledo.login)
        XCTAssertTrue(InAppWeb.loginFinished(login, url("https://ultra.edu.kuleuven.cloud/ultra/course")))
        XCTAssertFalse(InAppWeb.loginFinished(login, url("https://idp.kuleuven.be/idp/profile/SAML2/POST/SSO")))
        XCTAssertTrue(InAppWeb.loginFinished(url(Toledo.portalLogin), url("https://toledo.kuleuven.be/portal/#/home")))
        XCTAssertFalse(InAppWeb.loginFinished(url(Toledo.portal), url("https://toledo.kuleuven.be/portal/#/home")))
        XCTAssertTrue(InAppWeb.handles(url("https://kd.industria.be/modules/")))
        XCTAssertFalse(InAppWeb.handles(url("https://notindustria.be/")))
        XCTAssertFalse(InAppWeb.handles(url("http://industria.be/")))
    }
}

final class Stub: URLProtocol {
    struct Answer {
        var status = 200
        var headers: [String: String] = [:]
        let body: String
        static func json(_ body: String) -> Answer { Answer(body: body) }
    }

    nonisolated(unsafe) static var answers: [String: Answer] = [:]
    nonisolated(unsafe) static var asked: [String] = []

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }
    override func stopLoading() {}

    override func startLoading() {
        let url = request.url!
        let key = url.path + (url.query.map { "?" + $0 } ?? "")
        Self.asked.append(key)
        let signedIn = request.value(forHTTPHeaderField: "Cookie") == "session=1"
        let answer = signedIn ? Self.answers[key] ?? Answer(status: 404, body: "") : Answer(status: 401, body: "")
        let response = HTTPURLResponse(url: url, statusCode: answer.status, httpVersion: nil, headerFields: answer.headers)!
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: Data(answer.body.utf8))
        client?.urlProtocolDidFinishLoading(self)
    }
}
