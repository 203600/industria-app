import Foundation
import Observation

enum TimetableImportState { case idle, loading, noLink, failed }

@MainActor
@Observable
final class AppModel {
    private(set) var now = Date()
    private(set) var events: [IndustriaEvent]
    /// Nil while the app still shows the activities it was shipped with.
    private(set) var eventsUpdated: Date?
    private(set) var savedIds: Set<Int>
    private(set) var calendar: [CalendarEntry] = []
    private(set) var links: [CalendarSource: URL]
    /// Activities the student signed up for. Nil when not logged in to Industria.
    private(set) var signUps: Set<Int>?
    private(set) var shifts: MyShifts?
    /// The academic year in which the student said to be a member. A membership lasts one year.
    private var memberYear = 0
    /// What the student put in the agenda.
    private(set) var personal: [PersonalItem] = []
    private(set) var timetableImport = TimetableImportState.idle
    private(set) var refreshing = false
    private(set) var printCredit: PrintCredit?
    /// The page on screen is black in light mode too, so the clock above it has to be white.
    var blackPage = false
    private(set) var connecting: CalendarSource?
    var message: String?
    var settings = Settings() {
        didSet {
            if settings.language != oldValue.language { Lang.use(settings.language) }
            if !demo { store.settings = settings }
        }
    }

    let toledo: ToledoModel

    /// Fixed content for screenshots and interface tests: no network and nothing stored.
    private let demo: Bool
    private let store = Store()

    init(demo: Bool = false) {
        self.demo = demo
        toledo = ToledoModel(demo: demo)
        if demo {
            func lesson(_ title: String, _ day: Int, _ from: Int, _ to: Int) -> CalendarEntry {
                CalendarEntry(title: title, start: leuvenDate(2027, 2, day, from)!, end: leuvenDate(2027, 2, day, to)!,
                              location: "GT 03.14.01", source: .timetable)
            }
            now = leuvenDate(2027, 2, 9, 8)!
            events = snapshotEvents
            savedIds = []
            printCredit = PrintCredit(amount: "€2.35", at: leuvenDate(2027, 2, 8, 17, 30)!)
            Lang.use(ProcessInfo.processInfo.arguments.contains("-dutch") ? "nl" : "en")
            links = [.timetable: URL(string: "https://example.com/demo.ics")!]
            calendar = [lesson("Example class A", 9, 9, 11), lesson("Example class B", 9, 13, 15), lesson("Example class C", 11, 14, 16)]
        } else {
            events = store.events ?? snapshotEvents
            eventsUpdated = store.eventsUpdated
            savedIds = store.savedIds
            links = store.links
            signUps = store.signUps
            shifts = store.shifts
            memberYear = store.memberYear
            personal = store.personal
            settings = store.settings
            printCredit = store.printCredit
            Lang.use(settings.language)
            loadCalendars()
            // Earlier versions could link a Toledo calendar. Deadlines now come from the Toledo login.
            disconnect(.toledo)
        }
    }

    var today: Date { leuvenCalendar.startOfDay(for: now) }
    var upcoming: [IndustriaEvent] { events.filter { $0.effectiveEnd > now }.sorted { $0.start < $1.start } }
    var hasTimetable: Bool { links[.timetable] != nil }
    var member: Bool { memberYear == academicYear(today) }
    var courseColors: CourseColors {
        CourseColors(courses: toledo.courses.sorted { $0.id < $1.id }.map(\.name), classes: calendar.filter { !$0.allDay }.map(\.title))
    }

    func items(on day: Date) -> [DayItem] {
        ((events.map(DayItem.activity) + (shifts?.shifts ?? []).map(DayItem.shift) + (calendar + toledo.calendar).map(DayItem.entry))
            .filter { $0.occurs(on: day) }
            + personal.compactMap { $0.on(day) }.map(DayItem.personal)).sorted { $0.start < $1.start }
    }

    /// The coming reminders that the student asked for.
    var reminders: [Reminder] {
        if demo || settings.reminders.isEmpty { return [] }
        let mine = savedIds.union(signUps ?? [])
        let deadlines = toledo.signedIn ? toledo.calendar : ToledoModel.savedDeadlines
        let items = Plan.items(calendar: calendar + deadlines, shifts: shifts?.shifts ?? [], personal: personal,
                               events: events.filter { mine.contains($0.id) }, now: now)
        return Plan.reminders(items, settings.reminders, after: now)
    }

    func refreshIfStale() async {
        guard !demo else { return }
        now = Date()
        if let eventsUpdated, now.timeIntervalSince(eventsUpdated) < 6 * 3600 { return }
        await refresh(quiet: true)
    }

    func refresh(quiet: Bool = false) async {
        guard !demo, !refreshing else { return }
        refreshing = true
        now = Date()
        var failures: [String] = []
        do {
            events = try await Web.events()
            eventsUpdated = Date()
            store.events = events
            store.eventsUpdated = eventsUpdated
        } catch {
            failures.append(t("activities", "activiteiten", "activités"))
        }
        do { try await loadSignUps() } catch { failures.append(t("sign-ups", "inschrijvingen", "inscriptions")) }
        do { try await loadShifts() } catch { failures.append(t("shifts", "shiften", "shifts")) }
        for (source, link) in links {
            do { store.setFeed(source, try await Web.calendar(link)) } catch { failures.append(source.label) }
        }
        loadCalendars()
        refreshing = false
        if !failures.isEmpty && !quiet {
            message = t("Couldn't refresh \(failures.joined(separator: " and ")). Showing the last version.", "Kon \(failures.joined(separator: " en ")) niet vernieuwen. Je ziet de laatste versie.", "Actualisation impossible : \(failures.joined(separator: " et ")). Voici la dernière version.")
        }
    }

    /// Call after the student used Industria's pages, where they may have logged in, out or signed up.
    func accountPageClosed() async {
        guard !demo else { return }
        let wasLoggedIn = signUps != nil
        do {
            try await loadSignUps()
            try await loadShifts()
            if !wasLoggedIn && signUps != nil { message = t("You're logged in to Industria", "Je bent ingelogd bij Industria", "Tu es connecté à Industria") }
        } catch {
            message = t("Couldn't check your Industria account. Try again later.", "Kon je Industria-account niet nakijken. Probeer het later opnieuw.", "Impossible de vérifier ton compte Industria. Réessaie plus tard.")
        }
    }

    func logOut() async {
        await InAppWeb.logOut(of: ["industria.be"])
        signUps = nil
        store.signUps = nil
        shifts = nil
        store.shifts = nil
    }

    private func loadSignUps() async throws {
        if let cookie = await InAppWeb.cookieHeader(for: URL(string: Links.mySignUps)!) { signUps = try await Web.signUps(cookie: cookie) } else { signUps = nil }
        store.signUps = signUps
    }

    private func loadShifts() async throws {
        if let cookie = await InAppWeb.cookieHeader(for: URL(string: Links.myShifts)!) { shifts = try await Web.shifts(cookie: cookie) } else { shifts = nil }
        store.shifts = shifts
    }

    func setMember(_ member: Bool) {
        memberYear = member ? academicYear(today) : 0
        if !demo { store.memberYear = memberYear }
    }

    func savePersonal(_ item: PersonalItem) {
        personal = personal.filter { $0.id != item.id } + [item]
        if !demo { store.personal = personal }
    }

    func deletePersonal(_ id: UUID) {
        personal.removeAll { $0.id == id }
        if !demo { store.personal = personal }
    }

    /// Looks up the timetable in KU Loket, unless there is one or the student removed it.
    func importTimetable() {
        if !demo, !hasTimetable, store.autoTimetable { timetableImport = .loading }
    }

    /// `link` is empty when KU Loket has none, and nil when KU Loket could not be read.
    func timetableFound(_ link: String?) async {
        timetableImport = link == nil ? .failed : link!.isEmpty ? .noLink : .idle
        if let link, !link.isEmpty { await connect(.timetable, link) }
    }

    func printCreditFound(_ amount: String) {
        let credit = PrintCredit(amount: amount, at: .now)
        printCredit = credit
        if !demo { store.printCredit = credit }
    }

    func toggleSaved(_ id: Int) {
        if savedIds.remove(id) == nil { savedIds.insert(id) }
        if !demo { store.savedIds = savedIds }
    }

    func connect(_ source: CalendarSource, _ input: String) async {
        guard let link = Web.normaliseLink(input) else {
            message = t("That doesn't look like a calendar link. It should start with https://", "Dat lijkt geen agendalink. Een link begint met https://", "Ça ne ressemble pas à un lien d'agenda. Il doit commencer par https://")
            return
        }
        connecting = source
        defer { connecting = nil }
        do {
            let ics = try await Web.calendar(link)
            _ = try parse(source, ics)
            store.setFeed(source, ics)
            links[source] = link
            store.links = links
            store.autoTimetable = true
            loadCalendars()
            message = t("Your \(source.label) is connected", "Je \(source.label) is gekoppeld", "Connecté : \(source.label)")
        } catch {
            message = t("Couldn't read a calendar from that link. Check that you copied all of it.", "Kon geen agenda lezen via die link. Kijk na of je de hele link hebt gekopieerd.", "Impossible de lire un agenda avec ce lien. Vérifie que tu l'as copié en entier.")
        }
    }

    func disconnect(_ source: CalendarSource) {
        links[source] = nil
        calendar.removeAll { $0.source == source }
        if !demo {
            if source == .timetable { store.autoTimetable = false }
            store.links = links
            store.setFeed(source, nil)
        }
    }

    private func loadCalendars() {
        calendar = CalendarSource.allCases
            .flatMap { source in store.feed(source).flatMap { try? parse(source, $0) } ?? [] }
            .sorted { $0.start < $1.start }
    }

    private func parse(_ source: CalendarSource, _ ics: String) throws -> [CalendarEntry] {
        try CalendarParser.parse(
            ics, source: source,
            from: leuvenCalendar.date(byAdding: .day, value: -14, to: today)!,
            until: leuvenCalendar.date(byAdding: .month, value: 8, to: today)!)
    }
}

/// Everything the app keeps on the phone. Calendar links and feeds are private to the student, so
/// links are in the Keychain and feeds are left out of backups.
private struct Store {
    private let defaults = UserDefaults.standard
    private let folder: URL = {
        var url = URL.applicationSupportDirectory
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? url.setResourceValues(values)
        return url
    }()

    var savedIds: Set<Int> {
        get { Set(defaults.array(forKey: "saved") as? [Int] ?? []) }
        nonmutating set { defaults.set(Array(newValue), forKey: "saved") }
    }

    var settings: Settings {
        get { defaults.data(forKey: "settings").flatMap { try? JSONDecoder().decode(Settings.self, from: $0) } ?? Settings() }
        nonmutating set { defaults.set(try? JSONEncoder().encode(newValue), forKey: "settings") }
    }

    var memberYear: Int {
        get { defaults.integer(forKey: "memberYear") }
        nonmutating set { defaults.set(newValue, forKey: "memberYear") }
    }

    /// False after the student removed the timetable, so that it does not come back by itself.
    var autoTimetable: Bool {
        get { !defaults.bool(forKey: "timetableRemoved") }
        nonmutating set { defaults.set(!newValue, forKey: "timetableRemoved") }
    }

    var personal: [PersonalItem] {
        get { (try? Data(contentsOf: personalFile)).flatMap { try? JSONDecoder().decode([PersonalItem].self, from: $0) } ?? [] }
        nonmutating set { try? JSONEncoder().encode(newValue).write(to: personalFile, options: [.atomic, .completeFileProtection]) }
    }

    var signUps: Set<Int>? {
        get { (defaults.array(forKey: "signUps") as? [Int]).map(Set.init) }
        nonmutating set { defaults.set(newValue.map(Array.init), forKey: "signUps") }
    }

    var shifts: MyShifts? {
        get { defaults.data(forKey: "shifts").flatMap { try? JSONDecoder().decode(MyShifts.self, from: $0) } }
        nonmutating set { defaults.set(newValue.flatMap { try? JSONEncoder().encode($0) }, forKey: "shifts") }
    }

    var printCredit: PrintCredit? {
        get { defaults.data(forKey: "printCredit").flatMap { try? JSONDecoder().decode(PrintCredit.self, from: $0) } }
        nonmutating set { defaults.set(newValue.flatMap { try? JSONEncoder().encode($0) }, forKey: "printCredit") }
    }

    var eventsUpdated: Date? {
        get { defaults.object(forKey: "eventsUpdated") as? Date }
        nonmutating set { defaults.set(newValue, forKey: "eventsUpdated") }
    }

    var events: [IndustriaEvent]? {
        get { (try? Data(contentsOf: eventsFile)).flatMap { try? JSONDecoder().decode([IndustriaEvent].self, from: $0) } }
        nonmutating set { try? JSONEncoder().encode(newValue).write(to: eventsFile, options: .atomic) }
    }

    var links: [CalendarSource: URL] {
        get {
            var result: [CalendarSource: URL] = [:]
            for source in CalendarSource.allCases {
                result[source] = Keychain.read("link-\(source.rawValue)").flatMap { URL(string: $0) }
            }
            return result
        }
        nonmutating set {
            for source in CalendarSource.allCases { Keychain.write("link-\(source.rawValue)", newValue[source]?.absoluteString) }
        }
    }

    func feed(_ source: CalendarSource) -> String? { try? String(contentsOf: feedFile(source), encoding: .utf8) }

    func setFeed(_ source: CalendarSource, _ ics: String?) {
        if let ics {
            try? Data(ics.utf8).write(to: feedFile(source), options: [.atomic, .completeFileProtection])
        } else {
            try? FileManager.default.removeItem(at: feedFile(source))
        }
    }

    private var personalFile: URL { folder.appending(path: "personal.json") }
    private var eventsFile: URL { folder.appending(path: "events.json") }
    private func feedFile(_ source: CalendarSource) -> URL { folder.appending(path: "calendar-\(source.rawValue).ics") }
}

private enum Keychain {
    private static func query(_ key: String) -> [CFString: Any] {
        [kSecClass: kSecClassGenericPassword, kSecAttrService: "be.industriaapp", kSecAttrAccount: key]
    }

    static func read(_ key: String) -> String? {
        var query = query(key)
        query[kSecReturnData] = true
        var item: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess, let data = item as? Data else { return nil }
        return String(decoding: data, as: UTF8.self)
    }

    static func write(_ key: String, _ value: String?) {
        SecItemDelete(query(key) as CFDictionary)
        guard let value else { return }
        var item = query(key)
        item[kSecValueData] = Data(value.utf8)
        item[kSecAttrAccessible] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        SecItemAdd(item as CFDictionary, nil)
    }
}
