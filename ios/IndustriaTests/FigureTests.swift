import XCTest
@testable import Industria

final class FigureTests: XCTestCase {
    /// Made by avatars/seal.mjs for a made-up Test Person.
    private let figures = Data(#"{"2fca3bf13640c09f859fbb80e2848e75": "JqLu4ulmDr2kpHC9EaOPPsxMLx3oqXJRwFGv+VmsfqAeEdXolpdd/YRWvBGpLOcxXqV43FI8+WryWSY4nQQ3aYAKfwlccI6jBjWUjOARMZX+4PpH/IwCd2r3wghDyaur42rFvaJBv0PHIUMuqQfiByUDtJ9oSQsuNBxhzfgMdJ1ExUHCDfUdwqrGbXSWw+N0wCutqcd4DyYD5ZB83tPhqMSP5p4rT26H9n7lCUrlne1hKFxQ/QAYMp3/gSBpY6cNVajmpdekk1NGC1GTJo092kIlhGgtyareRlWUJhUZ5QIjiPV9QZ+PmIBKxL3ysuEBGZxtGUxYBaFqeT6e8GF1ohqB2Gka08JizTBMd8LgCNSfEzdQV9b473xQnraeMZDc3Jwrt5pMqh3v/haxWnndpACwnpxnT4UN8gzsLD4d1D1z5CpaMWn/3uE3FoWifDo2JqVH+b1gFlrGpfvF/YtweBGhc7/zjuNBkeYcNgdBCR8T/407868h1pTbnj6rHVukLnRwvSU4pG80rjNppeScxoUmKvSK4xJY/ivkVWi1Gw5NcGhPCIxELG6buT6msxfvvWRjdzezogf4t5eb8sgOeGt5A1y986RF7B2CWTPWq7LpNKbNEsSAqilXEmkjZ3uaASowLX1PXkkvparDDqdaOX1m6AOkCG+1DHMVSRhMlLkOEqibKTRuSiXmgSGkR0Qvm2vCyPWYg+lVTPl15SvWwonOR5B/ZUrcj37MbtlLRTOMfsJ89LfyCWtbG4aXKiY7pDOdQhBfH6m6hTMfBg+MODVQfvMm7R2DDO+jf1GbJ7f58T0rO3lQRjeiEzlm6d8Ua+K2kQ=="}"#.utf8)

    private func page(_ first: String, _ last: String) -> String {
        "<main><input name='profile-first_name' value='\(first)'><input name='profile-last_name' value='\(last)'></main>"
    }

    func testOpensOnlyTheFigureOfThePersonWhoIsLoggedIn() throws {
        XCTAssertTrue(try XCTUnwrap(Figure.of(page("Test", "Person"), figures: figures)).contains("#4e3323"))
        XCTAssertTrue(try XCTUnwrap(Figure.of(page(" T\u{e9}st", "per-son "), figures: figures)).contains("#4e3323"))
        XCTAssertNil(try Figure.of(page("Other", "Person"), figures: figures))
        XCTAssertNil(try Figure.of("<main></main>", figures: figures))
        XCTAssertNil(try Figure.of(page("Test", "Person"), figures: Data("{}".utf8)))
    }

    @MainActor
    func testTheGameStartsWithTheFigureAndTheRecords() {
        XCTAssertEqual(RunView.start(look: "{}", best: 12, laps: 25, night: true), "play({ look: {}, best: 12, bestLaps: 25, lang: '\(Lang.shared.code)', night: true })")
    }

    func testTheAppHasTheFigures() throws {
        XCTAssertEqual(try JSONDecoder().decode([String: Data].self, from: Figure.shipped).count, 45)
        XCTAssertNotNil(Bundle.main.url(forResource: "index", withExtension: "html", subdirectory: "figures"))
    }
}
