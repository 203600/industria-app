import Foundation

struct Course: Identifiable, Hashable, Codable {
    let id: String
    let name: String
    let code: String
    let community: Bool
    let lastOpened: Date?
}

/// Toledo has it, but the phone doesn't.
struct NotKept: Error {}

struct Announcement: Identifiable, Hashable {
    let id: String
    let course: String
    let title: String
    let html: String
    let posted: Date?
}

enum UpdateKind {
    case announcement, content, deadline, grade, test, message, other

    var label: String? {
        switch self {
        case .announcement: return t("Announcement", "Aankondiging", "Annonce")
        case .content: return t("New in the course", "Nieuw in het vak", "Nouveau dans le cours")
        case .deadline: return t("Deadline", "Deadline", "Échéance")
        case .grade: return t("Grade", "Punten", "Note")
        case .test: return "Test"
        case .message: return t("Message", "Bericht", "Message")
        case .other: return nil
        }
    }
}

/// Something new in a course. `courseCode` is the same as the `code` of a course.
struct ToledoUpdate: Identifiable, Hashable {
    let id: String
    let title: String
    let course: String
    let courseCode: String?
    let kind: UpdateKind
    let posted: Date?
    var read = false
}

/// What KU Leuven's own start page for Toledo knows. `unreadMail` is nil when it doesn't say.
struct Portal {
    let courses: [Course]
    let updates: [ToledoUpdate]
    var unreadMail: Int?
}

/// `recordings` is the list of lesson recordings, see `Gallery`.
enum ContentKind { case folder, document, file, link, task, recordings, other }

struct ContentItem: Identifiable, Hashable {
    let id: String
    let title: String
    let html: String
    let kind: ContentKind
    let url: String?
    var modified: Date?
    /// How long a recording takes, such as "1:25:30".
    var length: String?
}

struct Attachment: Identifiable, Hashable {
    let id: String
    let name: String
}

/// `score` is what the teacher shows, such as "14 / 20", or nil when there is no grade yet.
struct Grade: Identifiable, Hashable {
    let id: String
    let title: String
    let score: String?
    let due: Date?
}

struct NotSignedIn: Error {}

/// The file is a video, which plays without downloading it first.
struct IsVideo: Error { let name: String }

/// The space that the student gave Toledo files is used up.
struct NoRoom: Error {}

struct ToledoRefused: Error {
    let code: Int?
    /// The problem is at Toledo itself, such as during maintenance.
    var down: Bool { (code ?? 0) >= 500 }
}

/// Reads the student's own Toledo data through Blackboard's documented REST API, with the login
/// that the student did on KU Leuven's page. With `kept`, every answer is also kept on the phone. When
/// `offline`, only what was kept is read, and `onRead` hears what that was. The Android app has the same code in Toledo.kt.
struct Toledo {
    static let site = "https://ultra.edu.kuleuven.cloud"
    /// Sends the student to KU Leuven's login page, and back here afterwards.
    static let login = site + "/ultra/course"
    /// KU Leuven's own start page for Toledo. It runs apart from `site`, so it can work while that is down.
    static let portal = "https://toledo.kuleuven.be"
    /// The same start page, opened to log in to it. The app closes it when that is done.
    static let portalLogin = portal + "/portal/#/home"
    /// Asks Toledo on its own page whether the student is logged in, and gives 200 if so. The address
    /// alone doesn't tell, because an error page or an ended login can have the same one.
    static let signedInScript = "(function(){try{var r=new XMLHttpRequest();r.open('GET','/learn/api/public/v1/users/me',false);r.send();return r.status}catch(e){return 0}})()"

    static let portalSignedInScript = "(function(){try{var r=new XMLHttpRequest();r.open('GET','/portal/api/enrollments',false);r.send();return r.status==200&&r.responseText.trim().charAt(0)=='['?200:0}catch(e){return 0}})()"

    /// Gives the login cookies for an address.
    var cookies: (URL) async -> String?
    var configuration = URLSessionConfiguration.ephemeral
    var kept: Kept?
    var offline = false
    var onRead: (String) -> Void = { _ in }

    /// When Toledo last answered.
    var keptAt: Date? { kept?.date(api + "/v1/users/me") }

    private var api: String { Self.site + "/learn/api/public" }

    func userId() async throws -> String {
        guard let id = try await get(api + "/v1/users/me").text("id") else { throw Web.Failure() }
        return id
    }

    func courses(_ userId: String) async throws -> [Course] {
        try await pages("\(api)/v1/users/\(userId)/courses?expand=course&limit=100").compactMap { membership in
            guard let course = membership["course"] as? JSON, membership.isAvailable, course.isAvailable,
                  let id = course.text("id"), let name = course.text("name") else { return nil }
            return Course(id: id, name: name, code: course.text("courseId") ?? "",
                          community: course["organization"] as? Bool ?? false, lastOpened: membership.time("lastAccessed"))
        }
        .sorted { ($0.lastOpened ?? .distantPast) > ($1.lastOpened ?? .distantPast) }
    }

    func announcements(_ course: Course, limit: Int = 50) async throws -> [Announcement] {
        try await get("\(api)/v1/courses/\(course.id)/announcements?limit=\(limit)").results.compactMap {
            guard let id = $0.text("id") else { return nil }
            return Announcement(id: id, course: course.name, title: $0.text("title") ?? t("Announcement", "Mededeling", "Annonce"),
                                html: $0.html("body"), posted: $0.time("created") ?? $0.time("modified"))
        }
        .sorted { ($0.posted ?? .distantPast) > ($1.posted ?? .distantPast) }
    }

    /// The top level of a course, or the inside of `folder`.
    func contents(_ courseId: String, folder: String? = nil) async throws -> [ContentItem] {
        let path = folder.map { "contents/\($0)/children" } ?? "contents"
        return try await pages("\(api)/v1/courses/\(courseId)/\(path)?limit=100").compactMap { item in
            guard item.isAvailable, let id = item.text("id") else { return nil }
            let handler = item["contentHandler"] as? JSON
            let body = item.html("body"), title = item.text("title") ?? t("Untitled", "Zonder titel", "Sans titre")
            // One recording, as a link of its own.
            let settings = handler.flatMap { try? JSONSerialization.data(withJSONObject: $0) }.map { String(decoding: $0, as: UTF8.self) }
            let recording = settings.flatMap(Gallery.player)
            let kind = recording != nil ? .link : Self.kind((handler?.text("id") ?? "").lowercased(), title, item["hasChildren"] as? Bool ?? false)
            // Teachers mostly leave the name "Kaltura Media Gallery".
            let named = kind == .recordings && title.lowercased().contains("kaltura")
            return ContentItem(
                id: id, title: named ? t("Lesson recordings", "Lesopnames", "Enregistrements des cours") : title, html: body.isEmpty ? item.html("description") : body,
                kind: kind, url: recording ?? handler?.text("url"), modified: item.time("modified"))
        }
    }

    private static func kind(_ handler: String, _ title: String, _ hasChildren: Bool) -> ContentKind {
        func has(_ names: String...) -> Bool { names.contains { handler.contains($0) } }
        if has("blti") && (has("kalturamediagallery") || title.lowercased().contains("media gallery")) { return .recordings }
        // Ultra stores a page as a folder with one hidden "ultraDocumentBody" child.
        if has("folder", "lesson") || hasChildren { return .folder }
        if has("externallink") { return .link }
        if has("document", "blankpage") { return .document }
        if has("x-bb-file") { return .file }
        if has("asmt", "assignment", "test") { return .task }
        return .other
    }

    func attachments(_ courseId: String, _ contentId: String) async throws -> [Attachment] {
        do {
            return try await get("\(api)/v1/courses/\(courseId)/contents/\(contentId)/attachments").results.compactMap { file in
                file.text("id").map { Attachment(id: $0, name: file.text("fileName") ?? t("File", "Bestand", "Fichier")) }
            }
        } catch let refused as ToledoRefused where [400, 403, 404].contains(refused.code) {
            // Blackboard refuses this for content that can't have attachments, such as the text of an Ultra page.
            return []
        }
    }

    func attachmentURL(_ courseId: String, _ contentId: String, _ attachmentId: String) -> URL? {
        URL(string: "\(api)/v1/courses/\(courseId)/contents/\(contentId)/attachments/\(attachmentId)/download")
    }

    func grades(_ courseId: String, _ userId: String) async throws -> [Grade] {
        var scores: [String: JSON] = [:]
        for grade in try await pages("\(api)/v2/courses/\(courseId)/gradebook/users/\(userId)?limit=100") {
            if let column = grade.text("columnId") { scores[column] = grade }
        }
        return try await pages("\(api)/v2/courses/\(courseId)/gradebook/columns?limit=100").compactMap { column in
            guard let id = column.text("id") else { return nil }
            let possible = (column["score"] as? JSON)?.number("possible")
            return Grade(id: id, title: column.text("displayName") ?? column.text("name") ?? t("Grade", "Punt", "Note"),
                         score: scores[id].flatMap { Self.shownScore($0, possible) },
                         due: (column["grading"] as? JSON)?.time("due"))
        }
    }

    private static func shownScore(_ grade: JSON, _ possible: Double?) -> String? {
        func short(_ value: Double) -> String { value == value.rounded() ? String(Int(value)) : String(format: "%.1f", value) }
        let shown = grade["displayGrade"] as? JSON
        let score = shown?.number("score") ?? grade.number("score")
        if let score, let possible, possible > 0 { return "\(short(score)) / \(short(possible))" }
        return shown?.text("text") ?? grade.text("text") ?? score.map(short)
    }

    /// Deadlines and other calendar items. Blackboard refuses more than 16 weeks per request, counted in Belgian
    /// time, so 16 whole weeks are an hour too long when summer time starts in between.
    func calendar(from: Date) async throws -> [CalendarEntry] {
        let format = ISO8601DateFormatter()
        let since = format.string(from: from), until = format.string(from: from.addingTimeInterval(15 * 7 * 86_400))
        return try await pages("\(api)/v1/calendars/items?since=\(since)&until=\(until)&limit=200").compactMap {
            guard let end = $0.time("end") else { return nil }
            let deadline = $0.text("type") == "GradebookColumn"
            return CalendarEntry(title: $0.text("title") ?? t("Untitled", "Zonder titel", "Sans titre"), start: deadline ? end : $0.time("start") ?? end, end: end,
                                 location: $0.text("location") ?? $0.text("calendarName"), source: .toledo)
        }
        .sorted { $0.start < $1.start }
    }

    /// Saves the file at `url` in `folder`. Follows redirects itself, so cookies only go to their own site.
    /// Before downloading, it stops with `IsVideo` without `videos`, and with `NoRoom` when the file is larger than `room`.
    /// A presentation becomes a PDF, or stays as it is when Toledo has no PDF of it.
    func download(_ url: URL, to folder: URL, name: String? = nil, videos: Bool = true, room: Int? = nil, transfer: Transfer? = nil) async throws -> URL {
        let link = url.absoluteString
        if offline {
            guard let file = kept?.file(link) else { throw NotKept() }
            return file
        }
        if !videos, let name, Kept.isVideo(name) { throw IsVideo(name: name) }
        do {
            // The text of a link doesn't always say that it's a video.
            if !videos && name == nil || room != nil {
                let found = try await find(url)
                if !videos && found.video { throw IsVideo(name: found.name) }
                if let room, found.size > room { throw NoRoom() }
            }
            var pdf: URL?
            if let name, Self.isSlides(name) { pdf = await slides(url, to: folder, name: name) }
            var file: URL
            if let pdf { file = pdf } else { file = try await load(url, to: folder, name: name, transfer) }
            // Only the site knew the name.
            if name == nil, Self.isSlides(file.lastPathComponent), let pdf = await slides(url, to: folder, name: file.lastPathComponent) {
                try? FileManager.default.removeItem(at: file)
                file = pdf
            }
            // The student can have logged out in the meantime.
            try Task.checkCancellation()
            return kept?.keep(link, file: file) ?? file
        } catch let video as IsVideo {
            throw video
        } catch let full as NoRoom {
            throw full
        } catch {
            guard let file = kept?.file(link) else { throw error }
            return file
        }
    }

    static func isSlides(_ name: String) -> Bool { ["ppt", "pptx", "pps", "ppsx"].contains((name as NSString).pathExtension.lowercased()) }

    /// Saves the PDF that Toledo's own viewer shows for the presentation at `url`, or gives nil when there is none.
    private func slides(_ url: URL, to folder: URL, name: String) async -> URL? {
        guard !Archive.isFile(url), let pdf = try? await slidesPDF(url) else { return nil }
        return try? await load(pdf, to: folder, name: (name as NSString).deletingPathExtension + ".pdf", nil)
    }

    private func slidesPDF(_ url: URL) async throws -> URL? {
        // What Toledo itself adds to the address of a file to show it on the page.
        let render = "?locale=en_GB&isInlineRender=true&xythos-download=true&render=inline"
        guard let path = await storedPath(url), let link = URL(string: Self.site + path + render) else { return nil }
        let viewer = try await page(link).url
        // The viewer gets these still encoded.
        let about = URLComponents(url: viewer, resolvingAgainstBaseURL: false)?.percentEncodedQueryItems ?? []
        func value(_ name: String) -> String? { about.first { $0.name == name }?.value }
        guard let host = viewer.host, host.hasSuffix(".blackboard.com") || Self.site.hasSuffix("/" + host),
              let tenant = value("tenantId"), let hash = value("hash"), let original = value("originalUrl"),
              var address = URL(string: "https://\(host)/api/v1/tenants/\(tenant)/documents/\(hash)?url=\(original)") else { return nil }
        // The viewer makes the PDF when someone opens the file for the first time, which takes a while.
        for wait in [0.5, 1, 1.5, 2, 3, 4, 6, 8, 10, 10, 15, 15, 15] {
            let answer = try JSONSerialization.jsonObject(with: await page(address).data) as? JSON
            let urls = answer?["urls"] as? JSON
            switch answer?.text("status") {
            case "done": return urls?.text("pdf").flatMap { URL(string: $0) }.flatMap { $0.scheme == "https" ? $0 : nil }
            case "converting":
                guard let next = urls?.text("poll").flatMap({ URL(string: $0, relativeTo: address)?.absoluteURL }), next.scheme == "https" else { return nil }
                address = next
            default: return nil
            }
            try await Task.sleep(for: .seconds(wait))
        }
        return nil
    }

    /// Where Toledo itself keeps the file at `url`.
    private func storedPath(_ url: URL) async -> String? {
        let link = url.absoluteString
        if let item = link.range(of: "courses/[^/]+/contents/[^/]+(?=/attachments/)", options: .regularExpression),
           let about = URL(string: "\(Self.site)/learn/api/v1/\(link[item])"), let data = try? await page(about).data,
           let json = try? JSONSerialization.jsonObject(with: data) as? JSON, let details = json["contentDetail"] as? JSON,
           let file = (details["resource/x-bb-file"] as? JSON)?["file"] as? JSON, let path = file.text("permanentUrl").flatMap({ URLComponents(string: $0)?.percentEncodedPath }) {
            return path
        }
        var stored: String?
        _ = try? await find(url) { hop in
            if stored == nil, Self.site.hasSuffix("/" + (hop.host ?? "")), hop.path.hasPrefix("/bbcswebdav/") { stored = hop.path(percentEncoded: true) }
        }
        return stored
    }

    /// The last address of `url` and what is there.
    private func page(_ url: URL) async throws -> (url: URL, data: Data) {
        var address = url
        let session = session
        defer { session.finishTasksAndInvalidate() }
        for _ in 0..<6 {
            let (data, response) = try await session.data(for: request(address))
            guard let response = response as? HTTPURLResponse else { throw Web.Failure() }
            if response.statusCode == 200 { return (address, data) }
            address = try next(after: address, response)
        }
        throw Web.Failure()
    }

    /// The last address of a file, such as for a player, and what it is. `onHop` hears each address on the way.
    func find(_ url: URL, onHop: (URL) -> Void = { _ in }) async throws -> (url: URL, name: String, video: Bool, size: Int64) {
        var address = url
        let session = session
        defer { session.invalidateAndCancel() }
        for _ in 0..<6 {
            onHop(address)
            // This gives the answer before the file itself.
            let (_, response) = try await session.bytes(for: request(address))
            guard let response = response as? HTTPURLResponse else { throw Web.Failure() }
            if response.statusCode == 200 {
                let name = Self.safeName(response.suggestedFilename ?? "file")
                return (address, name, Kept.isVideo(name) || response.mimeType?.hasPrefix("video/") == true, response.expectedContentLength)
            }
            address = try next(after: address, response)
        }
        throw Web.Failure()
    }

    /// Where a file continues, or why it doesn't.
    private func next(after address: URL, _ response: HTTPURLResponse) throws -> URL {
        switch response.statusCode {
        case 301...308:
            guard let next = response.value(forHTTPHeaderField: "Location").flatMap({ URL(string: $0, relativeTo: address)?.absoluteURL }),
                  next.scheme == "https" else { throw Web.Failure() }
            // Otherwise the login page would be saved as the file.
            if next.host == "idp.kuleuven.be" || next.path.contains("/oidc/") { throw NotSignedIn() }
            return next
        case 401: throw NotSignedIn()
        default: throw ToledoRefused(code: response.statusCode)
        }
    }

    private func load(_ url: URL, to folder: URL, name: String?, _ transfer: Transfer?) async throws -> URL {
        var address = url
        for _ in 0..<6 {
            let (file, response) = try await session.download(for: request(address), delegate: transfer)
            guard let response = response as? HTTPURLResponse else { throw Web.Failure() }
            if response.statusCode == 200 {
                try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
                let target = folder.appending(path: Self.safeName(name ?? response.suggestedFilename ?? "file"))
                try? FileManager.default.removeItem(at: target)
                try FileManager.default.moveItem(at: file, to: target)
                return target
            }
            address = try next(after: address, response)
        }
        throw Web.Failure()
    }

    static func safeName(_ name: String) -> String {
        let clean = name.replacingOccurrences(of: #"[\\/:*?"<>|\p{Cntrl}]"#, with: "_", options: .regularExpression)
        return clean.isEmpty ? "file" : String(clean.suffix(120))
    }

    static func courseURL(_ courseId: String) -> String { "\(site)/ultra/courses/\(courseId)/outline" }

    /// A page of a course in Toledo itself, for what the app can't show, such as a video.
    static func pageURL(_ courseId: String, _ contentId: String) -> String {
        "\(site)/ultra/courses/\(courseId)/outline/edit/document/\(contentId)?courseId=\(courseId)&view=content"
    }

    /// Files on Toledo need the login, so the app downloads them instead of opening a page.
    static func isFile(_ url: URL) -> Bool {
        url.absoluteString.hasPrefix(site + "/") && (url.path.contains("/bbcswebdav/") || url.path.contains("/attachments/")) || Archive.isFile(url)
    }

    // MARK: The start page

    /// The start page has no texts of updates, only their titles. Its course numbers differ from Blackboard's.
    func portal() async throws -> Portal {
        let enrolled = try await portalList("enrollments").filter { $0["available"] as? Bool ?? true }
        func year(_ item: JSON) -> Int { item.id("academicYear").flatMap { Int($0) } ?? 0 }
        // Courses of earlier years stay in the list. Year 0 is for what isn't tied to a year.
        let current = enrolled.map(year).max() ?? 0
        let thisYear = enrolled.filter { [0, current].contains(year($0)) }
        func favorite(_ item: JSON) -> Bool { item["favorite"] as? Bool ?? false }
        let courses = (thisYear.filter(favorite) + thisYear.filter { !favorite($0) }).compactMap { item -> Course? in
            guard let name = item.text("title") else { return nil }
            return Course(id: item.text("learningUnitId") ?? name, name: name, code: item.text("learningUnitId") ?? "", community: item.text("type") == "community", lastOpened: nil)
        }
        let updates = try await portalList("events").compactMap { item -> ToledoUpdate? in
            guard item["dismissed"] as? Bool != true, let title = item.text("title") else { return nil }
            return ToledoUpdate(id: item.id("id") ?? title, title: title, course: item.text("source") ?? "", courseCode: item.id("sourceId"),
                                kind: Self.updateKind(item), posted: item.number("date").map { Date(timeIntervalSince1970: $0 / 1000) },
                                read: item["read"] as? Bool ?? false)
        }
        .sorted { ($0.posted ?? .distantPast) > ($1.posted ?? .distantPast) }
        // Without this number, the rest is still useful.
        let mail = (try? await get(Self.portal + "/portal/api/emails/unread"))?.number("value").map { Int($0) }
        return Portal(courses: Self.unique(courses), updates: Array(Self.unique(updates).prefix(50)), unreadMail: mail)
    }

    private static func updateKind(_ event: JSON) -> UpdateKind {
        switch event.text("subType") {
        case "announcement": return .announcement
        case "content": return .content
        case "due": return .deadline
        case "gradebook": return .grade
        case "test": return .test
        case "course_message": return .message
        default: return event.text("eventType") == "message" ? .message : .other
        }
    }

    private static func unique<Item: Identifiable>(_ items: [Item]) -> [Item] {
        var seen = Set<Item.ID>()
        return items.filter { seen.insert($0.id).inserted }
    }

    private func portalList(_ name: String) async throws -> [JSON] {
        let data = try await getData(Self.portal + "/portal/api/" + name)
        // The login page instead of the data.
        guard let list = try? JSONSerialization.jsonObject(with: data) as? [JSON] else { throw NotSignedIn() }
        return list
    }

    // MARK: Requests

    private var session: URLSession { URLSession(configuration: configuration, delegate: NoRedirects(), delegateQueue: nil) }

    private func request(_ url: URL) async -> URLRequest {
        // The archive is slow.
        var request = URLRequest(url: url, timeoutInterval: url.absoluteString.hasPrefix(Archive.site) ? 90 : 30)
        request.httpShouldHandleCookies = false
        request.setValue(await cookies(url), forHTTPHeaderField: "Cookie")
        return request
    }

    private func get(_ link: String) async throws -> JSON {
        guard let json = try JSONSerialization.jsonObject(with: await getData(link)) as? JSON else { throw Web.Failure() }
        return json
    }

    private func getData(_ link: String) async throws -> Data {
        if offline {
            guard let data = kept?.data(link) else { throw NotKept() }
            onRead(link)
            return data
        }
        guard let url = URL(string: link) else { throw Web.Failure() }
        let session = session
        defer { session.finishTasksAndInvalidate() }
        let (data, response) = try await session.data(for: request(url))
        let code = (response as? HTTPURLResponse)?.statusCode
        switch code {
        case 200:
            // A login page isn't an answer.
            if (try? JSONSerialization.jsonObject(with: data)) != nil { kept?.keep(link, data) }
            return data
        case 401: throw NotSignedIn()
        default: throw ToledoRefused(code: code)
        }
    }

    private func pages(_ first: String) async throws -> [JSON] {
        var all: [JSON] = []
        var next: String? = first
        for _ in 0..<10 {
            guard let link = next else { break }
            let page = try await get(link)
            all += page.results
            next = (page["paging"] as? JSON)?.text("nextPage")
                .flatMap { URL(string: $0, relativeTo: URL(string: Self.site))?.absoluteString }
                .flatMap { $0.hasPrefix(Self.site + "/") ? $0 : nil }
        }
        return all
    }
}

final class NoRedirects: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask, willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest) async -> URLRequest? { nil }
}

private typealias JSON = [String: Any]

private extension JSON {
    var results: [JSON] { self["results"] as? [JSON] ?? [] }
    var isAvailable: Bool { !["No", "Disabled"].contains((self["availability"] as? JSON)?.text("available") ?? "") }

    func text(_ key: String) -> String? { (self[key] as? String).flatMap { $0.isEmpty ? nil : $0 } }
    /// A number or text, as text.
    func id(_ key: String) -> String? { text(key) ?? (self[key] as? NSNumber)?.stringValue }
    func number(_ key: String) -> Double? { (self[key] as? NSNumber)?.doubleValue }

    func time(_ key: String) -> Date? {
        guard let text = text(key) else { return nil }
        let format = ISO8601DateFormatter()
        if let date = format.date(from: text) { return date }
        format.formatOptions.insert(.withFractionalSeconds)
        return format.date(from: text)
    }

    /// Text fields are plain HTML, or an object with the HTML in "rawText" in some versions.
    func html(_ key: String) -> String { (self[key] as? JSON)?.text("rawText") ?? text(key) ?? "" }
}
