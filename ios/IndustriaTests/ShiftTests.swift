import XCTest
@testable import Industria

/// The cards look like those on the page with all shifts. The other shifts are made up, because "My shifts" was empty.
final class ShiftTests: XCTestCase {
    private func page(_ shifts: String) -> String {
        """
        <main><div class="card"><h1>Mijn shiften</h1><div>Mijn punten <b>11</b></div>
        <p>Selecteer tot 3 activiteiten om shiften te bekijken.</p>
        <form><label><input type="checkbox" name="a" value="76">Croque bevraging 09 februari 2027, 11:00</label></form>
        \(shifts)<a class="btn" href="/shifts/">Alle shiften</a></div></main>
        """
    }

    func testReadsThePointsFromAPageWithoutShifts() throws {
        let html = page("<p>Je bent nog niet ingeschreven voor aankomende shiften.</p>")
        XCTAssertEqual(try ShiftParser.parse(html), MyShifts(points: 11, shifts: []))
        XCTAssertEqual(try ShiftParser.activityIds(html), [76])
    }

    func testReadsShiftsInCards() throws {
        let html = page("""
        <div class="list"><div class="card"><h5>Bar</h5><p><span>09 februari 2027, 18:00</span><span> – </span><span>20:00</span></p>
        <p><span class="material-symbols-outlined">location_on</span>Atrium</p><button>Uitschrijven</button></div>
        <div class="card"><h5>Opruim</h5><p>10 februari 2027</p><p>22:00 – 01:00</p></div></div>
        """)
        XCTAssertEqual(try ShiftParser.parse(html).shifts, [
            Shift(title: "Bar", start: leuvenDate(2027, 2, 9, 18)!, end: leuvenDate(2027, 2, 9, 20), location: "Atrium"),
            Shift(title: "Opruim", start: leuvenDate(2027, 2, 10, 22)!, end: leuvenDate(2027, 2, 11, 1), location: nil),
        ])
    }

    func testReadsTheCardsOfTheSite() throws {
        func card(_ time: String) -> String {
            """
            <article class="shifts-mobile-card card mb-2"><div class="card-body"><div class="small text-muted mb-1">Croque bevraging</div>
            <h2 class="h6 mb-1">Opbouw</h2><p class="small">Alles klaarzetten</p><p class="small mb-1">\(time)</p><p>1/2 ingeschreven</p></div></article>
            """
        }
        let read = try ShiftParser.parse(page(card("09/02/2027 10:00 – 11:00") + card("09/02/2027 22:00 – 01:00")))
        XCTAssertEqual(read, MyShifts(points: 11, shifts: [
            Shift(title: "Opbouw, Croque bevraging", start: leuvenDate(2027, 2, 9, 10)!, end: leuvenDate(2027, 2, 9, 11), location: nil),
            Shift(title: "Opbouw, Croque bevraging", start: leuvenDate(2027, 2, 9, 22)!, end: leuvenDate(2027, 2, 10, 1), location: nil),
        ]))
    }

    func testReadsShiftsInATable() throws {
        let html = page("""
        <table><tr><td>Bar</td><td>09 februari 2027, 18:00 – 20:00</td></tr>
        <tr><td>Kassa</td><td>10 februari 2027, 18:00 – 20:00</td></tr></table>
        """)
        XCTAssertEqual(try ShiftParser.parse(html).shifts.map(\.title), ["Bar", "Kassa"])
    }

    func testLeavesOutAShiftWithoutATime() throws {
        XCTAssertEqual(try ShiftParser.parse(page("<div><h5>Bar</h5><p>09 februari 2027</p></div>")).shifts, [])
    }
}
