import XCTest
@testable import Industria

final class PlanTests: XCTestCase {
    private let now = leuvenDate(2027, 2, 9, 8)!

    override func setUp() { Lang.use("en") }

    private func resource(_ name: String, _ type: String) throws -> String {
        try String(contentsOf: Bundle(for: PlanTests.self).url(forResource: name, withExtension: type)!, encoding: .utf8)
    }

    func testGivesRemindersOnlyForChosenKinds() {
        let hour = 3600.0
        let lesson = CalendarEntry(title: "Example class", start: now + hour, end: now + 3 * hour, location: "GT 03", source: .timetable)
        let past = CalendarEntry(title: "Past class", start: now - 3 * hour, end: now - hour, location: nil, source: .timetable)
        let shift = Shift(title: "Example shift", start: now + 24 * hour, end: nil, location: nil)
        let training = PersonalItem(title: "Training", start: now - 7 * 24 * hour + 10 * hour, end: now - 7 * 24 * hour + 11 * hour, weekly: true)
        let items = Plan.items(calendar: [past, lesson], shifts: [shift], personal: [training], events: [], now: now)
        XCTAssertEqual(items.map(\.title), ["Example class", "Training", "Example shift", "Training"])
        XCTAssertEqual(Plan.reminders(items, [.classes: 15, .shift: 60], after: now).map(\.at), [now + 0.75 * hour, now + 23 * hour])
        XCTAssertEqual(Plan.reminders(items, [.classes: 15, .shift: 60], after: now + 0.75 * hour).count, 1)
    }

    func testReadsTheRealMagazine() async throws {
        for slug in ["t-magazine", "t-magazine-en"] {
            let issues = Magazine.issues(try await IndustriaPages.page(slug))
            print("LIVE", slug, issues.map(\.title))
            XCTAssertGreaterThanOrEqual(issues.count, 5)
        }
    }

    func testReadsAnAlbum() throws {
        XCTAssertEqual(
            Album.parse("<h1>Example party</h1><script>init({'collectionId':12,'collectionUrlKey':'example2026','allGalleries':[{'rank':0,'slug':'highlights'},{'rank':1,'slug':'bar'}],'a':[{'slug':'no'}]})</script>"),
            Album.Info(title: "Example party", id: "12", key: "example2026", sets: ["highlights", "bar"]))
        XCTAssertNil(Album.parse("<h1>Password</h1>"))
        let (photos, last) = try Album.photos(Data(#"{"content":"[{\"pathMedium\":\"\/\/images.example\/a-medium.jpg\",\"pathXxlarge\":\"\/\/images.example\/a-xxlarge.jpg\"}]","isLastPage":false}"#.utf8))
        XCTAssertEqual(photos, [Photo(small: URL(string: "https://images.example/a-medium.jpg")!, large: URL(string: "https://images.example/a-xxlarge.jpg")!)])
        XCTAssertFalse(last)
    }

    @MainActor func testReadsARealAlbum() async throws {
        let album = Album(URL(string: "https://media.industria.be/goldents2025/")!)
        var photos: [Photo] = []
        while case let part = try await album.next(), !part.isEmpty { photos += part }
        print("LIVE", album.title, photos.count)
        XCTAssertEqual(photos.count, 21)
    }

    func testReadsTheRealAlbums() async throws {
        for slug in ["media", "media-en"] {
            let albums = Albums.on(try await IndustriaPages.page(slug))
            print("LIVE", slug, albums.map(\.title))
            XCTAssertGreaterThanOrEqual(albums.count, 5)
            XCTAssertTrue(albums.allSatisfy { $0.text?.isEmpty == false })
        }
    }

    func testFollowsThePhonesLanguage() {
        for (phone, code) in ["nl-BE": "nl", "fr-FR": "fr", "en-US": "en", "de-DE": "en"] {
            Lang.use(nil, phone: phone)
            XCTAssertEqual(Lang.shared.code, code)
        }
        Lang.use("fr", phone: "nl-BE")
        XCTAssertEqual(Lang.shared.code, "fr")
    }

    func testReadsPrintCredit() {
        XCTAssertEqual(PrintCredit.amount("Balance €2.35"), "€2.35")
        XCTAssertEqual(PrintCredit.amount("Overzicht\nSaldo:\n€ 1.002,35\nAfdrukken 12"), "€ 1.002,35")
        XCTAssertEqual(PrintCredit.amount("Solde : -€0,10"), "-€0,10")
        XCTAssertNil(PrintCredit.amount("Print Credit Top-Up\nAmount to add €5.00"))
        XCTAssertNil(PrintCredit.amount("Balance history 12 January"))
    }

    func testOnlyTellsAboutNewerVersions() throws {
        let json = #"{"android": {"build": 50, "version": "0.40.0"}, "iphone": {"build": 27, "version": "0.24.0"}}"#
        XCTAssertEqual(try AppUpdate.parse(json, installed: 26), AppUpdate(build: 27, version: "0.24.0"))
        XCTAssertNil(try AppUpdate.parse(json, installed: 27))
    }

    func testKeepsSettings() throws {
        var settings = Settings(language: "nl", reminders: [.classes: 30], hidden: [.alma], favouriteDishes: ["a \"b\""])
        settings.move(.today, by: -1)
        XCTAssertEqual(settings.home, [.activities, .shortcuts, .today, .exams, .magazine, .recup, .alma, .library, .photos])
        XCTAssertEqual(try JSONDecoder().decode(Settings.self, from: JSONEncoder().encode(settings)), settings)
        XCTAssertEqual(try JSONDecoder().decode(Settings.self, from: Data("{}".utf8)), Settings(toured: false))
    }

    func testReadsLibraries() throws {
        let libraries = Dictionary(uniqueKeysWithValues: try Libraries.parse(try resource("libraries", "json"), now).map { ($0.id, $0) })
        XCTAssertEqual(Set(libraries.keys), ["agora", "cba", "ebib", "rbib"])
        let arenberg = try XCTUnwrap(libraries["cba"]), afternoon = leuvenDate(2027, 2, 9, 14)!
        XCTAssertEqual(try XCTUnwrap(arenberg.fill(afternoon)), 312.0 / 700, accuracy: 0.001)
        XCTAssertEqual(arenberg.status(afternoon), "Open until 22:00")
        XCTAssertEqual(arenberg.status(leuvenDate(2027, 2, 9, 7)!), "Opens at 08:30")
        XCTAssertEqual(arenberg.status(leuvenDate(2027, 2, 9, 23)!), "Closed")
        XCTAssertEqual(libraries["agora"]?.status(afternoon), "Open until midnight")
        XCTAssertEqual(libraries["ebib"]?.status(afternoon), "Closed")
        XCTAssertEqual(libraries["rbib"]?.status(afternoon), "Hours unknown")
    }

    func testFindsRooms() {
        XCTAssertEqual(Rooms.page("GT 03.13.05"), "https://www.kuleuven.be/kulag/nl/lokaal/861-02-031305/onderwijs")
        XCTAssertEqual(Rooms.page("GT 00.2.02"), "https://www.kuleuven.be/kulag/nl/lokaal/861-02-00202/onderwijs")
        XCTAssertNil(Rooms.page("200K 00.06"))
    }

    func testReadsFreeRecupShifts() throws {
        let list = try RecupList.parse(try resource("recup", "html"))
        let days = Dictionary(uniqueKeysWithValues: list.map { ($0.date, $0) })
        XCTAssertEqual(days[leuvenDate(2027, 2, 14)!]?.free, [
            RecupShift(role: .bar, from: "21:00", to: nil, free: 1), RecupShift(role: .steward, from: "23:00", to: "02:00", free: 2),
            RecupShift(role: .photographer, from: "23:00", to: "01:00", free: 1),
        ])
        XCTAssertEqual(days[leuvenDate(2027, 2, 21)!], RecupDay(date: leuvenDate(2027, 2, 21)!, party: "TESTPARTY", free: []))
        XCTAssertEqual(days[leuvenDate(2027, 2, 15)!]?.party, "BIG QUIZ")
        XCTAssertNil(days[leuvenDate(2027, 2, 22)!]?.party)
        // The date in the list has a typing error, so the weekday counts.
        XCTAssertNotNil(days[leuvenDate(2027, 3, 15)!])
        XCTAssertFalse("\(list)".contains("Example"))
        XCTAssertEqual(
            try RecupList.contact("<p>stuur een berichtje naar Robin Example via <a href='https://www.facebook.com/robin.example'>Facebook Messenger</a></p>"),
            RecupContact(name: "Robin", url: "https://m.me/robin.example"))
    }

    func testReadsRecupsPrices() throws {
        let html = """
        <ul class="sppb-nav"><li><a data-toggle="sppb-tab" href="#tab0"> Van 't vat </a></li><li><a data-toggle="sppb-tab" href="#tab1"> Sterke Drank </a></li></ul>
        <div class="sppb-tab-pane" id="tab0"><p><br/>Bier 25cl<span>€ 1.50</span></p><p><span>€ 3.00</span></p><p>Tripel 33cl<br/>Blond 33cl<span>€ 2.50</span></p><p><span>&nbsp;</span></p></div>
        <div class="sppb-tab-pane" id="tab1"><p>Gin</p><p>Bombay&nbsp;Sapphire<span>€ 3.00</span></p></div>
        """
        XCTAssertEqual(try RecupPrices.parse(html), [
            RecupPriceGroup(title: "Van 't vat", lines: [RecupPrice(name: "Bier 25cl", price: "€1.50"), RecupPrice(name: "Tripel 33cl", price: "€3.00"), RecupPrice(name: "Blond 33cl", price: "€2.50")]),
            RecupPriceGroup(title: "Sterke Drank", lines: [RecupPrice(name: "Gin", price: nil), RecupPrice(name: "Bombay Sapphire", price: "€3.00")]),
        ])
    }

    func testReadsTheRealRecupPrices() async throws {
        let groups = try await RecupPrices.load()
        print("LIVE prices \(groups.map { "\($0.title) \($0.lines.count)" })")
        XCTAssertGreaterThan(groups.count, 4)
    }

    func testReadsTheRealRecupList() async throws {
        let (days, contact) = try await RecupList.load(from: leuvenDate(2026, 12, 25)!)
        print("LIVE recup \(days.count) days, \(days.reduce(0) { $0 + $1.free.count }) free, coordinator found: \(contact.name != "Recup")")
        XCTAssertFalse(days.isEmpty)
    }
}
