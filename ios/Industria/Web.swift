import Foundation

/// A site asks the app to slow down.
struct SiteBusy: Error {}

/// Network access. Toledo.swift has its own, because it needs the student's login.
enum Web {
    struct Failure: Error {}

    private static let session: URLSession = {
        let config = URLSessionConfiguration.ephemeral
        config.timeoutIntervalForRequest = 20
        return URLSession(configuration: config)
    }()

    /// Activities from this month and the next three.
    static func events(from now: Date = Date()) async throws -> [IndustriaEvent] {
        var ids: [Int] = []
        for offset in 0..<4 {
            let month = leuvenCalendar.date(byAdding: .month, value: offset, to: leuvenCalendar.startOfMonth(now))!
            let parts = leuvenCalendar.dateComponents([.year, .month], from: month)
            let query = String(format: "%04d-%02d", parts.year!, parts.month!)
            let html = try await text(URL(string: "https://app.industria.be/activities/?month=\(query)")!)
            for id in try EventParser.listIds(html) where !ids.contains(id) { ids.append(id) }
        }
        var events: [IndustriaEvent] = []
        for id in ids {
            let html = try await text(URL(string: "https://app.industria.be/activities/\(id)/")!)
            if let event = try EventParser.detail(id: id, html: html) { events.append(event) }
        }
        if !ids.isEmpty && events.isEmpty { throw Failure() }
        return events.sorted { $0.start < $1.start }
    }

    /// Ids of the activities the student signed up for, or nil when `cookie` is not logged in.
    /// The site sends visitors without a login from this page to its welcome page.
    static func signUps(cookie: String) async throws -> Set<Int>? {
        var request = URLRequest(url: URL(string: Links.mySignUps)!)
        request.setValue(cookie, forHTTPHeaderField: "Cookie")
        request.httpShouldHandleCookies = false
        let (data, response) = try await session.data(for: request)
        guard (response as? HTTPURLResponse)?.statusCode == 200 else { throw Failure() }
        guard let path = response.url?.path, path.hasPrefix("/activities/me") else { return nil }
        return Set(try EventParser.listIds(String(decoding: data, as: UTF8.self)))
    }

    static func calendar(_ link: URL) async throws -> String {
        let ics = try await text(link)
        guard ics.contains("BEGIN:VCALENDAR") else { throw Failure() }
        return ics
    }

    static func text(_ url: URL) async throws -> String {
        let (data, response) = try await session.data(from: url)
        if (response as? HTTPURLResponse)?.statusCode == 429 { throw SiteBusy() }
        guard (response as? HTTPURLResponse)?.statusCode == 200, data.count < 8_000_000 else { throw Failure() }
        return String(decoding: data, as: UTF8.self)
    }

    /// Cleans up a pasted calendar link. Nil when it is not a secure web address.
    static func normaliseLink(_ input: String) -> URL? {
        let link = input.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "^webcals?://", with: "https://", options: [.regularExpression, .caseInsensitive])
        guard let url = URL(string: link), url.scheme?.lowercased() == "https", url.host?.isEmpty == false else { return nil }
        return url
    }
}

extension Calendar {
    func startOfMonth(_ date: Date) -> Date { self.date(from: dateComponents([.year, .month], from: date))! }
}
