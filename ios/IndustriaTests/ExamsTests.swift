import XCTest
@testable import Industria

final class ExamsTests: XCTestCase {
    func testReadsExamsFromKuLoket() throws {
        // 1799712000000 is 12 January 2027 in UTC.
        let answer = """
        {"d":{"results":[
            {"moduleCode":"X2","moduleTitle":"Later","examDate":"20270120","examBegtime":"PT00H00M00S","examEndtime":"PT00H00M00S","groupInfo":"See Toledo"},
            {"moduleCode":"X1","moduleTitle":"Example","evaluationText":"Written","examDate":"/Date(1799712000000)/","examBegtime":"PT09H00M00S","examEndtime":"PT12H30M00S",
             "toLocation":{"results":[{"roomName":"aula","mnemonic":"MSI1","roomNumber":"00.20","street":"Erasmusplein 2"},{"roomName":"X1 01.02 (lab)","mnemonic":"X1","roomNumber":"01.02","buildingName":"Campus X","city":"Aalst"}]}},
            {"moduleCode":"X3","moduleTitle":"No date yet","examDate":null}]}}
        """
        let exams = try XCTUnwrap(Exam.parse(answer))
        XCTAssertEqual(exams, [
            Exam(title: "Example", start: leuvenDate(2027, 1, 12, 9)!, end: leuvenDate(2027, 1, 12, 12)!.addingTimeInterval(1800), location: "MSI1 - 00.20 (aula); X1 01.02 (lab), Campus X, Aalst", note: "Written"),
            Exam(title: "Later", start: leuvenDate(2027, 1, 20)!, location: "See Toledo", allDay: true),
        ])
        XCTAssertEqual(Exam.parse(#"{"d":{"results":[]}}"#), [])
        XCTAssertNil(Exam.parse("Log in"))
        XCTAssertNil(Exam.parse(#"{"error":{"code":"x"}}"#))
    }

    /// However KU Loket spreads the room over its fields, this is how its own page writes it.
    func testRoomsSayWhereTheyAre() throws {
        func room(_ json: String) throws -> String? { Place.read(try XCTUnwrap(JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any])) }
        for json in [
            #"{"roomName":"aula","mnemonic":"AV","roomNumber":"01.12"}"#,
            #"{"roomName":"aula","mnemonic":"AV 01.12"}"#,
            #"{"roomName":"aula","buildingNumber":"122-20","roomNumber":"010012","roomId":"122-20-010012"}"#,
            #"{"__metadata":{"uri":"https://x/LocationSet('122-20-010012')"},"roomName":"aula","mnemonic":""}"#,
            #"{"roomName":"aula","somethingNew":"AV","another":{"number":"01.12"}}"#,
            #"{"roomName":"AV - 01.12 (aula)"}"#,
        ] { XCTAssertEqual(try room(json), "AV - 01.12 (aula)", json) }
        // As KU Loket answers for Groep T and for a PC room, whose name must not be read as the building ICTS.
        func real(_ code: String, _ number: String, _ name: String) throws -> String? { try room(#"{"mnemonic":"\#(code)","roomNumber":"\#(number)","roomName":"\#(name)","buildingName":"","buildingNumber":"","street":"","city":""}"#) }
        XCTAssertEqual(try real("GT", "00.2.02", "Grote aula"), "GT - 00.2.02 (Grote aula)")
        XCTAssertEqual(try real("VHI", "01.24", "ICTS PC-klas F1 (31pc)"), "VHI - 01.24 (ICTS PC-klas F1 (31pc))")
        XCTAssertEqual(try real("NEW", "01.24", "ICTS PC-klas F1 (31pc)"), "NEW - 01.24 (ICTS PC-klas F1 (31pc))")
        XCTAssertEqual(try real("", "", "ICTS PC-klas F1 (31pc)"), "ICTS PC-klas F1 (31pc)")
        XCTAssertEqual(Place.corrected("ICTS - 01.24 (ICTS PC-klas F1 (31pc)); GT - 00.2.02 (x)"), "01.24 (ICTS PC-klas F1 (31pc)); GT - 00.2.02 (x)")
        XCTAssertEqual(Place.corrected("ICTS - 00.10 (aula)"), "ICTS - 00.10 (aula)")
        XCTAssertEqual(try room(#"{"roomName":"aula","mnemonic":"","buildingName":null}"#), "aula")
        Lang.use("en")
        let places = Place.all("AV - 01.12 (aula); GT - 03.14.01 (lab)")
        XCTAssertEqual(places.first?.building?.name, "Auditoriacomplex")
        XCTAssertEqual(places.first?.building?.address, "Parkstraat 49, 3000 Leuven")
        XCTAssertEqual(places.map(\.page), ["https://www.kuleuven.be/kulag/en/lokaal/122-20-010012/onderwijs", "https://www.kuleuven.be/kulag/en/lokaal/861-02-031401/onderwijs"])
        let more = Place.all("GT - 00.2.02 (Grote aula); VHI - 01.24 (ICTS PC-klas F1 (31pc)); NEW - 03.B040 (lab)")
        XCTAssertEqual(more.map(\.page), ["https://www.kuleuven.be/kulag/en/lokaal/861-02-00202/onderwijs", "https://www.kuleuven.be/kulag/en/lokaal/108-01-010024/onderwijs", nil])
        XCTAssertEqual(more[1].building?.name, "Van Den Heuvelinstituut")
        XCTAssertEqual(more[2].number, "03.B040")
        XCTAssertEqual(["aula", "AV - 01.12 (aula)", nil].map { Exam(title: "X", start: leuvenDate(2027, 1, 21)!, location: $0).placed }, [false, true, true])
    }

    func testExamsBelongToAPeriod() {
        func label(_ month: Int, _ day: Int, year: Int = 2027) -> String { ExamPeriod(leuvenDate(year, month, day)!).label }
        XCTAssertEqual(Set([label(11, 9, year: 2026), label(1, 11), label(2, 5)]), ["Exam period of January 2027"])
        XCTAssertEqual(Set([label(6, 1), label(7, 2)]), ["Exam period of June 2027"])
        XCTAssertEqual(Set([label(8, 16), label(9, 4)]), ["Exam period of August and September 2027"])
    }

    func testExamsJoinThePlan() throws {
        let now = leuvenDate(2027, 1, 10, 8)!, day = 24 * 3600.0
        let own = PersonalItem(title: "Oral", start: now.addingTimeInterval(day), end: now.addingTimeInterval(day + 3600), exam: true)
        XCTAssertEqual(try JSONDecoder().decode(PersonalItem.self, from: JSONEncoder().encode(own)), own)
        let written = Exam(title: "Written", start: now.addingTimeInterval(2 * day))
        let items = Plan.items(calendar: [], shifts: [], personal: [own], events: [], exams: [written], now: now)
        XCTAssertEqual(items.map(\.title), ["Oral", "Written"])
        XCTAssertTrue(items.allSatisfy { $0.kind == .exam })
    }

    func testNewHomePartsGetTheirPlace() throws {
        let old = try JSONDecoder().decode(Settings.self, from: Data(#"{"home":["photos","activities","shortcuts","today","magazine","recup","alma","library"]}"#.utf8))
        XCTAssertEqual(Array(old.home.prefix(5)), [.photos, .activities, .shortcuts, .exams, .today])
        XCTAssertEqual(old.home.count, HomeSection.allCases.count)
    }

    func testSearchIgnoresAccentsAndOrder() {
        func item(_ title: String, _ words: String = "") -> Findable { Findable(title: title, detail: "", words: words) {} }
        let all = [item("Beginselen van chemie"), item("Désiré Collen", "bib"), item("Chemie"), item("Labo", "chemie")]
        func find(_ query: String) -> [String] { Search.find(query, all).map(\.title) }
        XCTAssertEqual(find("chemie"), ["Chemie", "Beginselen van chemie", "Labo"])
        XCTAssertEqual(find("collen DESIRE"), ["Désiré Collen"])
        XCTAssertEqual(find("bib"), ["Désiré Collen"])
        XCTAssertEqual(find("  "), [])
    }

    func testShippedSongsAreComplete() {
        XCTAssertGreaterThanOrEqual(Songs.shipped.count, 50)
        XCTAssertTrue(Songs.shipped.allSatisfy { $0.text.count > 100 && $0.origin != nil })
    }
}
