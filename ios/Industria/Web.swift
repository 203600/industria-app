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
        guard let html = try await accountPage(Links.mySignUps, cookie: cookie) else { return nil }
        return Set(try EventParser.listIds(html))
    }

    /// The student's own shifts, or nil when `cookie` is not logged in.
    static func shifts(cookie: String) async throws -> MyShifts? {
        guard let page = try await accountPage(Links.myShifts, cookie: cookie) else { return nil }
        var result = try ShiftParser.parse(page)
        for id in try ShiftParser.activityIds(page).prefix(10) {
            guard let more = try await accountPage("\(Links.myShifts)?a=\(id)", cookie: cookie) else { continue }
            for shift in try ShiftParser.parse(more).shifts where !result.shifts.contains(shift) { result.shifts.append(shift) }
        }
        result.shifts.sort { $0.start < $1.start }
        return result
    }

    /// The academic year of the student's membership, or nil when their account page doesn't clearly show one,
    /// and whether they may open the site's administration.
    /// The page itself is for `Figure`; the app doesn't keep it.
    static func account(cookie: String, current: Int) async throws -> (year: Int?, admin: Bool, page: String) {
        guard let page = try await accountPage(Links.account, cookie: cookie) else { return (nil, false, "") }
        return (try MembershipParser.year(page, current: current), try MembershipParser.isAdmin(page), page)
    }

    /// All shifts of Industria's activities, also the full ones.
    static func openShifts(cookie: String) async throws -> [OpenShift] {
        guard let page = try await accountPage(Links.allShifts, cookie: cookie) else { throw Failure() }
        var shifts: [OpenShift] = []
        // The page only shows the shifts of activities that are picked.
        for id in try ShiftParser.activityIds(page).prefix(10) {
            guard let picked = try await accountPage("\(Links.allShifts)?a=\(id)", cookie: cookie) else { throw Failure() }
            shifts += try CrewParser.shifts(picked, id: id)
        }
        return shifts
    }

    static func rewards(cookie: String) async throws -> [Reward] {
        guard let page = try await accountPage(Links.myRewards, cookie: cookie) else { throw Failure() }
        return try CrewParser.rewards(page)
    }

    private static func accountPage(_ link: String, cookie: String) async throws -> String? {
        let url = URL(string: link)!
        var request = URLRequest(url: url)
        request.setValue(cookie, forHTTPHeaderField: "Cookie")
        request.httpShouldHandleCookies = false
        let (data, response) = try await session.data(for: request)
        guard (response as? HTTPURLResponse)?.statusCode == 200 else { throw Failure() }
        guard let path = response.url?.path, path.hasPrefix(url.path) else { return nil }
        return String(decoding: data, as: UTF8.self)
    }

    static func calendar(_ link: URL) async throws -> String {
        let ics = try await text(link)
        guard ics.contains("BEGIN:VCALENDAR") else { throw Failure() }
        return ics
    }

    /// A page that anyone can read, or as it was the last time when it can't be loaded.
    static func kept(_ link: String) async throws -> String {
        guard let url = URL(string: link) else { throw Failure() }
        do {
            let page = try await text(url)
            Kept.pages.keep(link, Data(page.utf8))
            return page
        } catch {
            guard let data = Kept.pages.data(link) else { throw error }
            return String(decoding: data, as: UTF8.self)
        }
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
