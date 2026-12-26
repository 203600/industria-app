import XCTest
@testable import Industria

final class MembershipTests: XCTestCase {
    private func year(_ html: String) throws -> Int? {
        try MembershipParser.year("<nav><a>Word lid</a></nav><main><h1>Mijn account</h1>\(html)</main>", current: 2026)
    }

    func testReadsTheAccountPage() throws {
        let form = "<form><label>Voornaam</label><input value='An'><button>Opslaan</button></form><h2>Wachtwoord</h2>"
        XCTAssertEqual(try year("<div>Je bent lid voor het academiejaar 2026-2027.</div>" + form), 2026)
        XCTAssertEqual(try year("<div>Je bent lid voor het academiejaar 2025-2026.</div>" + form), 2025)
        XCTAssertNil(try year("<div>Je bent geen lid voor het academiejaar 2026-2027.</div>" + form))
    }

    func testKnowsWhoMayOpenTheAdministration() throws {
        XCTAssertTrue(try MembershipParser.isAdmin("<nav><a href='/admin/'>Admin</a></nav><main></main>"))
        XCTAssertFalse(try MembershipParser.isAdmin("<nav><a href='/user/'>Account</a></nav><main>/admin/</main>"))
    }

    func testReadsOtherWordings() throws {
        XCTAssertEqual(try year("<dl><dt>Membership</dt><dd>2026 – 27</dd></dl>"), 2026)
        XCTAssertEqual(try year("<p>You are a member</p>"), 2026)
    }

    func testDoesNotGuess() throws {
        XCTAssertNil(try year("<p>Academiejaar 2026-2027</p>"))
        XCTAssertNil(try year("<h2>Lidmaatschap 2026-2027</h2><p>Je bent nog geen lid.</p>"))
        XCTAssertNil(try year("<p>Lid 2026-2031</p>"))
    }
}
