import XCTest
@testable import Industria

final class ExamsTests: XCTestCase {
    func testReadsExamsFromKuLoket() throws {
        // 1799712000000 is 12 January 2027 in UTC.
        let answer = """
        {"d":{"results":[
            {"moduleCode":"X2","moduleTitle":"Later","examDate":"20270120","examBegtime":"PT00H00M00S","examEndtime":"PT00H00M00S","groupInfo":"See Toledo"},
            {"moduleCode":"X1","moduleTitle":"Example","evaluationText":"Written","examDate":"/Date(1799712000000)/","examBegtime":"PT09H00M00S","examEndtime":"PT12H30M00S",
             "toLocation":{"results":[{"roomName":"Large hall","mnemonic":"GT 00.01.02","buildingName":"Campus X"},{"roomName":"Campus X A102","mnemonic":"a102","buildingName":"Campus X"}]}},
            {"moduleCode":"X3","moduleTitle":"No date yet","examDate":null}]}}
        """
        let exams = try XCTUnwrap(Exam.parse(answer))
        XCTAssertEqual(exams, [
            Exam(title: "Example", start: leuvenDate(2027, 1, 12, 9)!, end: leuvenDate(2027, 1, 12, 12)!.addingTimeInterval(1800), location: "Large hall, GT 00.01.02, Campus X; Campus X A102", note: "Written"),
            Exam(title: "Later", start: leuvenDate(2027, 1, 20)!, location: "See Toledo", allDay: true),
        ])
        XCTAssertEqual(Exam.parse(#"{"d":{"results":[]}}"#), [])
        XCTAssertNil(Exam.parse("Log in"))
        XCTAssertNil(Exam.parse(#"{"error":{"code":"x"}}"#))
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
