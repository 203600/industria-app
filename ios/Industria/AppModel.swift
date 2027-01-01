import Foundation
import UserNotifications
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
    /// The academic year of the membership on their Industria account, or 0 when unknown.
    private var accountYear = 0
    /// Their Industria account may open the site's administration.
    private(set) var admin = false
    /// How their 3D figure looks, for praesidium members who are logged in.
    private(set) var figure: String?
    var ownFigure: String? { signUps == nil ? nil : figure }
    /// What the student put in the agenda.
    private(set) var personal: [PersonalItem] = []
    private(set) var timetableImport = TimetableImportState.idle
    /// From KU Loket, also the ones that are over.
    private(set) var loketExams: [Exam] = []
    private(set) var examImport = false
    /// From the calendars on the phone that the student chose.
    private(set) var phone: [CalendarEntry] = []
    /// Added by the student.
    var songs: [Song] = [] { didSet { if !demo { store.songs = songs } } }
    // The games keep going while the student looks at something else.
    var mexico = Mexico()
    var pimpampet: Pimpampet?
    var circle: CircleGame?
    /// The players of Mexico, Pimpampet and Circle of Death.
    var partyNames = Array(repeating: "", count: 4)
    var undercover: Undercover?
    var undercoverSetup = UndercoverSetup()
    var four = FourInARow()
    var fourOpponent = Opponent.person
    var chess = ChessGame()
    var chessOpponent = Opponent.person
    var bombCategories: Set<String> = []
    private(set) var refreshing = false
    private(set) var erased = false
    private(set) var erasing = false
    /// A newer version of the app, or nil when this is the newest.
    private(set) var update: AppUpdate?
    private var updateChecked: Date?
    private(set) var printCredit: PrintCredit?
    /// How many pages on screen are black in light mode too, so the clock above them has to be white.
    /// Going from one to the other, the new page appears before the old one is gone.
    var blackPages = 0
    private(set) var connecting: CalendarSource?
    var message: String?
    var settings = Settings() {
        didSet {
            if settings.language != oldValue.language { Lang.use(settings.language) }
            if !demo { store.settings = settings }
            if settings.phoneCalendars != oldValue.phoneCalendars { loadPhone() }
        }
    }

    let toledo: ToledoModel
    let notes: NoteShelf

    /// Fixed content for screenshots and interface tests: no network and nothing stored.
    let demo: Bool
    private let store = Store()

    init(demo: Bool = false) {
        self.demo = demo
        toledo = ToledoModel(demo: demo)
        let example = FileManager.default.temporaryDirectory.appending(path: "example notes")
        if demo { try? FileManager.default.removeItem(at: example) }
        notes = NoteShelf(store: demo ? NoteStore(folder: example) : .standard)
        if demo {
            func lesson(_ title: String, _ day: Int, _ from: Int, _ to: Int) -> CalendarEntry {
                CalendarEntry(title: title, start: leuvenDate(2027, 2, day, from)!, end: leuvenDate(2027, 2, day, to)!,
                              location: "GT 03.14.01", source: .timetable)
            }
            now = leuvenDate(2027, 2, 9, 8)!
            events = snapshotEvents
            savedIds = []
            printCredit = PrintCredit(amount: "€2.35", at: leuvenDate(2027, 2, 8, 17, 30)!)
            loketExams = [Exam(title: "Example course B", start: leuvenDate(2027, 2, 21, 9)!, end: leuvenDate(2027, 2, 21, 12), location: "AV - 01.12 (aula)", note: "Written"),
                           Exam(title: "Example course C", start: leuvenDate(2027, 6, 14, 9)!, end: leuvenDate(2027, 6, 14, 12))]
            Lang.use(ProcessInfo.processInfo.arguments.contains("-dutch") ? "nl" : "en")
            links = [.timetable: URL(string: "https://example.com/demo.ics")!]
            if ProcessInfo.processInfo.arguments.contains("-crew") {
                signUps = []
                shifts = MyShifts(points: 11, shifts: [])
                admin = true
                figure = "{ skin: '#f3c9ab', hair: '#4e3323', shirt: 'TEST', style: { front: 0.6, side: 0, top: 0.17, sides: 0.05 } }"
            }
            calendar = [lesson("Example class A", 9, 9, 11), lesson("Example class B", 9, 13, 15), lesson("Example class C", 11, 14, 16)]
            settings.toured = !ProcessInfo.processInfo.arguments.contains("-tour")
            if ProcessInfo.processInfo.arguments.contains("-update") { update = AppUpdate(build: 999, version: "9.9") }
        } else {
            events = store.events ?? snapshotEvents
            eventsUpdated = store.eventsUpdated
            savedIds = store.savedIds
            links = store.links
            signUps = store.signUps
            shifts = store.shifts
            memberYear = store.memberYear
            accountYear = store.accountYear
            admin = store.admin
            figure = store.figure
            personal = store.personal
            settings = store.settings
            loketExams = store.exams
            songs = store.songs
            printCredit = store.printCredit
            Lang.use(settings.language)
            loadCalendars()
            loadPhone()
            // Earlier versions could link a Toledo calendar. Deadlines now come from the Toledo login.
            disconnect(.toledo)
        }
    }

    var today: Date { leuvenCalendar.startOfDay(for: now) }
    var upcoming: [IndustriaEvent] { events.filter { $0.effectiveEnd > now }.sorted { $0.start < $1.start } }
    var hasTimetable: Bool { links[.timetable] != nil }
    /// The exams to come, soonest first.
    var exams: [Exam] { (loketExams + personal.filter(\.isExam).map(\.asExam)).filter { $0.over > now }.sorted { $0.start < $1.start } }
    var allSongs: [Song] { (Songs.shipped + songs).sorted { Search.plain($0.title) < Search.plain($1.title) } }
    var member: Bool { memberYear == academicYear(today) || memberConfirmed }
    /// Their Industria account says so.
    var memberConfirmed: Bool { signUps != nil && accountYear == academicYear(today) }
    var courseColors: CourseColors {
        CourseColors(courses: (!toledo.courses.isEmpty ? toledo.courses : !toledo.archived.isEmpty ? toledo.archived : toledo.portal?.courses ?? []).sorted { $0.id < $1.id }.map(\.name), classes: calendar.filter { !$0.allDay }.map(\.title))
    }

    func items(on day: Date) -> [DayItem] {
        let entries = (calendar + toledo.calendar + phone).map(DayItem.entry)
        let exams = (loketExams + personal.filter(\.isExam).map(\.asExam)).map(DayItem.exam)
        let dated = events.map(DayItem.activity) + (shifts?.shifts ?? []).map(DayItem.shift) + entries + exams
        let own = personal.filter { !$0.isExam }.compactMap { $0.on(day) }.map(DayItem.personal)
        return (dated.filter { $0.occurs(on: day) } + own).sorted { $0.start < $1.start }
    }

    /// The coming reminders that the student asked for.
    var reminders: [Reminder] {
        if demo || settings.reminders.isEmpty { return [] }
        let mine = savedIds.union(signUps ?? [])
        let deadlines = toledo.signedIn ? toledo.calendar : ToledoModel.savedDeadlines
        let items = Plan.items(calendar: calendar + deadlines, shifts: shifts?.shifts ?? [], personal: personal,
                               events: events.filter { mine.contains($0.id) }, exams: loketExams, now: now)
        return Plan.reminders(items, settings.reminders, after: now)
    }

    func refreshIfStale() async {
        guard !demo else { return }
        now = Date()
        loadPhone()
        await checkForUpdate()
        // A new version of the app can show things that the old one didn't load.
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String
        let newVersion = store.refreshedBy != version
        store.refreshedBy = version
        if !newVersion, let eventsUpdated, now.timeIntervalSince(eventsUpdated) < 6 * 3600 { return }
        await refresh(quiet: true)
    }

    /// Older versions keep working, so nothing happens when this fails.
    private func checkForUpdate() async {
        if let updateChecked, now.timeIntervalSince(updateChecked) < 6 * 3600 { return }
        guard let newest = try? await AppUpdate.check() else { return }
        update = newest
        updateChecked = now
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
        setAccount(nil, admin: false)
    }

    private func setAccount(_ year: Int?, admin: Bool, figure: String? = nil) {
        accountYear = year ?? 0
        store.accountYear = accountYear
        self.admin = admin
        store.admin = admin
        self.figure = figure
        store.figure = figure
    }

    /// All shifts of Industria's activities, also the full ones.
    func openShifts() async throws -> [OpenShift] {
        guard !demo else {
            func shift(_ title: String, _ hour: Int, _ taken: Int, _ places: Int) -> OpenShift {
                OpenShift(title: title, start: leuvenDate(2027, 2, 11, hour)!, end: leuvenDate(2027, 2, 11, hour + 2), activity: "Example activity", activityId: 1,
                          description: title == "Set up" ? "Put the tables ready" : nil, taken: taken, places: places, points: 2)
            }
            return [shift("Set up", 17, 1, 3), shift("Bar", 19, 4, 4), shift("Clean up", 21, 0, 1)]
        }
        guard let cookie = await InAppWeb.cookieHeader(for: URL(string: Links.allShifts)!) else { throw Web.Failure() }
        return try await Web.openShifts(cookie: cookie)
    }

    func rewards() async throws -> [Reward] {
        guard !demo else { return [Reward(title: "Example token", description: "For one drink", points: 5), Reward(title: "Example shirt", description: "In your size", points: 20)] }
        guard let cookie = await InAppWeb.cookieHeader(for: URL(string: Links.myRewards)!) else { throw Web.Failure() }
        return try await Web.rewards(cookie: cookie)
    }

    /// Removes everything the app keeps on the phone, also the logins.
    func eraseEverything() async {
        guard !erasing else { return }
        erasing = true
        if !demo {
            await InAppWeb.eraseEverything()
            // Something that is still loading would otherwise store its result afterwards.
            while refreshing || toledo.loading { try? await Task.sleep(for: .milliseconds(100)) }
            store.erase()
            notes.store.erase()
            Plan.schedule([])
            ToledoNews.schedule(false)
            UNUserNotificationCenter.current().removeAllDeliveredNotifications()
        }
        erased = true
    }

    private func loadSignUps() async throws {
        if let cookie = await InAppWeb.cookieHeader(for: URL(string: Links.mySignUps)!) { signUps = try await Web.signUps(cookie: cookie) } else { signUps = nil }
        store.signUps = signUps
    }

    private func loadShifts() async throws {
        if let cookie = await InAppWeb.cookieHeader(for: URL(string: Links.myShifts)!) { shifts = try await Web.shifts(cookie: cookie) } else { shifts = nil }
        store.shifts = shifts
        // Not worth a warning: without this, students can still say it themselves.
        guard let cookie = await InAppWeb.cookieHeader(for: URL(string: Links.account)!) else {
            return setAccount(nil, admin: false)
        }
        do {
            let account = try await Web.account(cookie: cookie, current: academicYear(today))
            let figure = try await Task.detached { try Figure.of(account.page, figures: Figure.shipped) }.value
            setAccount(account.year, admin: account.admin, figure: figure)
        } catch {}
    }

    /// The names of all courses, to put a note in.
    var courseNames: [String] { Set(toledo.every.map(\.name)).sorted() }

    /// Without a course, the class that is on now says what the note is about.
    func newNote(course: String?) {
        let lesson = course != nil ? nil : calendar.first { $0.source == .timetable && $0.start.addingTimeInterval(-600) <= now && now < $0.end }?.title
        notes.new(course: course, lesson: lesson, courses: toledo.courses.map(\.name), day: now)
    }

    func addNotes(_ files: [URL], course: String?) {
        let made = notes.add(files, course: course).count, missing = files.count - made
        message = missing == 0 ? t("Notes added: \(made)", "Notities toegevoegd: \(made)", "Notes ajoutées : \(made)")
            : t("Couldn't open \(missing) of \(files.count) files. Only PDFs without a password work.", "Kon \(missing) van de \(files.count) bestanden niet openen. Enkel pdf's zonder wachtwoord werken.", "Impossible d'ouvrir \(missing) fichiers sur \(files.count). Seuls les PDF sans mot de passe fonctionnent.")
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

    /// Looks for the exams in KU Loket, at most twice a day unless `now`.
    func importExams(now: Bool = false) {
        guard !demo else { return }
        if !now, let checked = store.examsChecked, Date().timeIntervalSince(checked) < 12 * 3600 { return }
        examImport = true
    }

    /// `exams` is nil when KU Loket could not be read. Then the ones from last time stay.
    func examsFound(_ exams: [Exam]?, asked: Bool = false) {
        examImport = false
        guard let exams else { return }
        loketExams = exams
        store.exams = exams
        store.examsChecked = Date()
        if asked { message = exams.isEmpty ? t("KU Loket has no exams for you yet", "KU Loket heeft nog geen examens voor jou", "KU Loket n'a pas encore d'examens pour toi") : t("Exams found: \(exams.count)", "Examens gevonden: \(exams.count)", "Examens trouvés : \(exams.count)") }
    }

    /// Reads the calendars on the phone again, which other apps can have changed.
    private func loadPhone() {
        guard !demo else { return }
        let chosen = settings.phoneCalendars, today = today
        Task {
            phone = await Task.detached {
                PhoneCalendars.entries(chosen, from: leuvenCalendar.date(byAdding: .day, value: -14, to: today)!, to: leuvenCalendar.date(byAdding: .month, value: 8, to: today)!)
            }.value
        }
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

    func erase() {
        for source in CalendarSource.allCases { Keychain.write("link-\(source.rawValue)", nil) }
        for folder in [folder, URL.cachesDirectory, URL.temporaryDirectory] {
            let files = (try? FileManager.default.contentsOfDirectory(at: folder, includingPropertiesForKeys: nil)) ?? []
            for file in files { try? FileManager.default.removeItem(at: file) }
        }
        URLCache.shared.removeAllCachedResponses()
        HTTPCookieStorage.shared.removeCookies(since: .distantPast)
        for key in defaults.dictionaryRepresentation().keys { defaults.removeObject(forKey: key) }
    }

    var savedIds: Set<Int> {
        get { Set(defaults.array(forKey: "saved") as? [Int] ?? []) }
        nonmutating set { defaults.set(Array(newValue), forKey: "saved") }
    }

    var settings: Settings {
        get { Settings.saved }
        nonmutating set { defaults.set(try? JSONEncoder().encode(newValue), forKey: "settings") }
    }

    var accountYear: Int {
        get { defaults.integer(forKey: "accountYear") }
        nonmutating set { defaults.set(newValue, forKey: "accountYear") }
    }

    var figure: String? {
        get { defaults.string(forKey: "figure") }
        nonmutating set { defaults.set(newValue, forKey: "figure") }
    }

    var admin: Bool {
        get { defaults.bool(forKey: "admin") }
        nonmutating set { defaults.set(newValue, forKey: "admin") }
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

    var exams: [Exam] {
        get {
            let exams = defaults.data(forKey: "exams").flatMap { try? JSONDecoder().decode([Exam].self, from: $0) } ?? []
            return exams.map { exam in
                var exam = exam
                exam.location = Place.corrected(exam.location)
                return exam
            }
        }
        nonmutating set { defaults.set(try? JSONEncoder().encode(newValue), forKey: "exams") }
    }

    /// Has a new name since the app reads the whole place of an exam, so that it asks KU Loket again after the update.
    var examsChecked: Date? {
        get { defaults.object(forKey: "examsChecked4") as? Date }
        nonmutating set { defaults.set(newValue, forKey: "examsChecked4") }
    }

    var songs: [Song] {
        get { defaults.data(forKey: "songs").flatMap { try? JSONDecoder().decode([Song].self, from: $0) } ?? [] }
        nonmutating set { defaults.set(try? JSONEncoder().encode(newValue), forKey: "songs") }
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

    /// The version of the app that last loaded everything.
    var refreshedBy: String? {
        get { defaults.string(forKey: "refreshedBy") }
        nonmutating set { defaults.set(newValue, forKey: "refreshedBy") }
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
