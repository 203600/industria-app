import Foundation
import SwiftSoup

/// When pages couldn't be read.
private actor FailedPages {
    private(set) var times: [String: Date] = [:]
    func add(_ link: String) { times[link] = .now }
}

/// KU Leuven's temporary archive with the files of all courses, for as long as Blackboard is offline. It's a site
/// without an API, so this reads its pages, with the login that the student did there. Archive.kt reads the pages
/// the same way.
struct Archive {
    static let site = "https://lms-backup.icts.kuleuven.be"
    /// Sends the student to KU Leuven's login page if needed, and back here afterwards.
    static let login = site + "/"
    /// Gives 200 when the page in the app shows the student's courses.
    static let signedInScript = "(function(){return document.querySelector('.portal-course-list')?200:0})()"
    static let playerPage = "https://cdnapisec.kaltura.com/p/2375821/embedPlaykitJs/uiconf_id/50977782?iframeembed=true&entry_id="
    private static let prefix = "archive "
    private static let recordingsId = "recordings"

    /// Gives the login cookies for an address.
    var cookies: (URL) async -> String?
    let kept: Kept
    var configuration = URLSessionConfiguration.ephemeral
    private let failed = FailedPages()

    /// The courses in the archive have other numbers than in Toledo itself, so that both can be in the app.
    static func has(_ courseId: String) -> Bool { courseId.hasPrefix(prefix) }

    static func link(_ courseId: String) -> String { "\(site)/courses/\(courseId.dropFirst(prefix.count))" }

    static func isFile(_ url: URL) -> Bool { url.absoluteString.hasPrefix(site + "/courses/") && url.path.contains("/files/") }

    func courses() async throws -> [Course] { try Self.courses(try await page(Self.login)) }

    func contents(_ courseId: String, folder: String? = nil) async throws -> [ContentItem] {
        try Self.contents(try await page(Self.link(courseId)), folder: folder)
    }

    func attachments(_ courseId: String, _ contentId: String) async throws -> [Attachment] {
        try Self.attachments(try await page(Self.link(courseId)), contentId)
    }

    /// The site has a hard time, so a page is only read again after an hour. When that fails, the kept one does for
    /// ten minutes, because every item in a course asks for the same page.
    private func page(_ link: String) async throws -> String {
        let read = kept.date(link) ?? .distantPast, failure = await failed.times[link] ?? .distantPast
        if read.timeIntervalSinceNow > -3600 || failure.timeIntervalSinceNow > -600, let data = kept.data(link) { return String(decoding: data, as: UTF8.self) }
        do {
            let data = try await load(link)
            kept.keep(link, data)
            return String(decoding: data, as: UTF8.self)
        } catch {
            // After logging in, the page has to be read again.
            if !(error is NotSignedIn) { await failed.add(link) }
            // Also without a login, for what the student opened before.
            guard let data = kept.data(link) else { throw error }
            return String(decoding: data, as: UTF8.self)
        }
    }

    private func load(_ link: String) async throws -> Data {
        guard let url = URL(string: link) else { throw Web.Failure() }
        var request = URLRequest(url: url, timeoutInterval: 90)
        request.httpShouldHandleCookies = false
        request.setValue(await cookies(url), forHTTPHeaderField: "Cookie")
        let session = URLSession(configuration: configuration, delegate: NoRedirects(), delegateQueue: nil)
        defer { session.finishTasksAndInvalidate() }
        let data: Data, response: URLResponse
        do {
            (data, response) = try await session.data(for: request)
        } catch let error as URLError where error.code == .timedOut {
            throw SiteBusy()
        }
        switch (response as? HTTPURLResponse)?.statusCode ?? 0 {
        case 200: break
        // On to the login.
        case 300...399, 401, 403: throw NotSignedIn()
        case 429, 500...599: throw SiteBusy()
        default: throw Web.Failure()
        }
        let page = try SwiftSoup.parse(String(decoding: data, as: UTF8.self))
        guard try page.select(".portal-course-list").first() != nil else { throw NotSignedIn() }
        // It's still collecting the files of this course.
        if link != Self.login, try Self.materials(page) == nil, try Self.recordingTree(page) == nil { throw SiteBusy() }
        return data
    }

    // MARK: Reading the pages

    static func courses(_ html: String) throws -> [Course] {
        let all = try SwiftSoup.parse(html).select(".portal-course").compactMap { row -> Course? in
            guard let code = try row.select(".portal-course-id").first()?.text(),
                  let name = try row.select(".portal-course-name a").first()?.text() else { return nil }
            // Communities have a K where courses have a B.
            return Course(id: prefix + code, name: name, code: code, community: code.split(separator: "-").contains("K"), lastOpened: nil)
        }
        return all.filter { !$0.community } + all.filter(\.community)
    }

    /// The id of an item is its place, such as "0.2" for the third item in the first folder.
    static func contents(_ html: String, folder: String?) throws -> [ContentItem] {
        let page = try SwiftSoup.parse(html)
        if folder == recordingsId { return try recordings(page) }
        guard let root = try materials(page) else { return try folder == nil ? videos(page) : [] }
        let place = folder.map { root.inside($0) } ?? root
        let sections = (folder == nil ? root : place?.kids("ul", "portal-tree").first)?.sections ?? []
        let items = sections.enumerated().map { index, section -> ContentItem in
            let hasMore = section.kids("ul", "portal-tree").contains { !$0.kids("li").isEmpty }
            return ContentItem(id: (folder.map { $0 + "." } ?? "") + "\(index)", title: section.heading, html: "", kind: hasMore ? .folder : .document, url: nil)
        }
        guard let folder else { return items + (try videos(page)) }
        // A folder with files of its own next to other folders.
        guard let place, !place.files.isEmpty else { return items }
        return [ContentItem(id: folder, title: place.heading, html: "", kind: .file, url: nil)] + items
    }

    static func attachments(_ html: String, _ contentId: String) throws -> [Attachment] {
        try (materials(SwiftSoup.parse(html))?.inside(contentId)?.files ?? []).compactMap { file in
            let links = try file.select("a").map { try $0.attr("href") }
            guard let link = links.first(where: { $0.contains("/files/") && !$0.hasSuffix("/view") }),
                  let url = URL(string: link, relativeTo: URL(string: login))?.absoluteString else { return nil }
            let name = file.kids("span").first?.ownText().trimmingCharacters(in: .whitespaces) ?? ""
            return Attachment(id: url, name: name.isEmpty ? t("File", "Bestand", "Fichier") : name)
        }
    }

    private static func materials(_ page: Document) throws -> Element? {
        if let tab = try page.getElementById("panel-course-materials") { return try tab.select(".portal-tree").first() }
        guard let tree = try withoutTabs(page), try tree.select(".portal-kaltura-item").isEmpty() else { return nil }
        return tree
    }

    /// A course with both files and lesson recordings has a tab for each. Other courses have no tabs.
    private static func withoutTabs(_ page: Document) throws -> Element? { try page.select("section.portal-panel > .portal-tree").first() }

    private static func recordingTree(_ page: Document) throws -> Element? {
        if let tab = try page.getElementById("panel-kaltura") { return tab }
        guard let tree = try withoutTabs(page), try !tree.select(".portal-kaltura-item").isEmpty() else { return nil }
        return tree
    }

    private static func videos(_ page: Document) throws -> [ContentItem] {
        try recordings(page).isEmpty ? [] : [ContentItem(id: recordingsId, title: t("Lesson recordings", "Lesopnames", "Enregistrements des cours"), html: "", kind: .folder, url: nil)]
    }

    /// The links to recordings go to a site that doesn't exist. The archive itself shows this player instead.
    private static func player(_ link: Element) throws -> String {
        let href = try link.attr("href"), entry = try link.attr("data-kaltura-entry-id")
        let id = entry.isEmpty ? href.components(separatedBy: "/media/t/").dropFirst().first ?? "" : entry
        return id.range(of: #"^\w+$"#, options: .regularExpression) == nil ? href : playerPage + id
    }

    /// The id of the lesson recording that `url` shows.
    static func recording(_ url: URL) -> String? {
        let link = url.absoluteString
        return link.hasPrefix(playerPage) ? String(link.dropFirst(playerPage.count)) : nil
    }

    /// Where a recording plays from. The first adapts to the connection and can have subtitles, the others are one file.
    static func streams(_ recording: String) -> [URL] {
        ["applehttp/protocol/https/a.m3u8", "url/protocol/https/flavorParamIds/487081/a.mp4", "url/protocol/https/a.mp4"].compactMap {
            URL(string: "https://cdnapisec.kaltura.com/p/2375821/sp/237582100/playManifest/entryId/\(recording)/format/\($0)")
        }
    }

    private static func recordings(_ page: Document) throws -> [ContentItem] {
        try (recordingTree(page)?.select(".portal-section").array() ?? []).flatMap { section -> [ContentItem] in
            try section.select("a").array().compactMap { link -> ContentItem? in
                guard try link.attr("href").hasPrefix("https://") else { return nil }
                let url = try player(link), name = try link.text()
                return ContentItem(id: url, title: name.replacingOccurrences(of: "+", with: " ").removingPercentEncoding ?? name,
                                   html: "<p>\(section.heading.replacingOccurrences(of: "&", with: "&amp;").replacingOccurrences(of: "<", with: "&lt;"))</p>", kind: .link, url: url)
            }
        }
    }
}

private extension Element {
    func kids(_ tag: String, _ name: String? = nil) -> [Element] {
        children().array().filter { $0.tagName() == tag && (name == nil || $0.hasClass(name!)) }
    }

    /// The folders and items directly in this list.
    var sections: [Element] {
        children().array().flatMap { $0.tagName() == "li" ? $0.kids("details", "portal-section") : $0.tagName() == "details" && $0.hasClass("portal-section") ? [$0] : [] }
    }

    var files: [Element] { kids("ul", "portal-file-list").flatMap { $0.kids("li", "portal-file") } }

    var heading: String {
        kids("summary").first?.children().array().first { $0.tagName().hasPrefix("h") }.flatMap { try? $0.text() } ?? t("Untitled", "Zonder titel", "Sans titre")
    }

    /// The folder or item at the place `id`, starting from the top of the course.
    func inside(_ id: String) -> Element? {
        var list: Element? = self, found: Element?
        for part in id.split(separator: ".") {
            guard let index = Int(part), let sections = list?.sections, sections.indices.contains(index) else { return nil }
            found = sections[index]
            list = found?.kids("ul", "portal-tree").first
        }
        return found
    }
}
