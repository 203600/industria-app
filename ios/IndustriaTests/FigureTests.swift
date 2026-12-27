import XCTest
@testable import Industria

final class FigureTests: XCTestCase {
    /// Made by avatars/seal.mjs for the made-up Test Person and Second Runner.
    private let figures = Data(#"{"162c39a7ea39034207f6fe26a2babf46": "WLTv7XoIvfafeiGXwsCGtod9k8T9Qq2axQtJY/TJc4fI1tTESPdGsj0e10EqaWbLShzyALOuJKi1cXBs2ZiSzh5ZVr/kxsCispO5GkWLzVOWsWaikh/GNS1hywoAbZZMoTY6nZEE8c6nmtkZC/SDayk2UODVv3HIYnAlEN9enefLuygxDYTLdKJs3l/6UBsh2piLI3YTkJ07VPcCkS7cS6ZpiFv788H6eZdX3eEFQkRB9Wcd+iIf+F+Ollqalo1Ta96BqAOzAbbJGPfYGpICwJJCHP0A3YO0yflke7K/WRwQjMYshN7zs41Fe7emoj8UGxVj8IBRYQIujAnh7+zii0WKmFkknbOlarYuW4pZtrBT+eLsijrUi1P/A8+v0WGPsejsEmlPwTiVhplrSBTYuXJGWtcDYy1JgrgCv1qBJd6KDC6p9BU3NAAMYiDxnohIE2M8/UPIX+9JAbIXo5ZwAIgjKst3R4puA4Psd4Db/H/LTL8f1Stfxvi/tpjTxsrXQ9hOmZzxsCwQ2pMMjSC4iMJEBX0WyfV4+B3URu84AMnuRUUMIDR0iF6xyOJ6N0tWwAxF0WPEHZAHxw3XvX8SBNYWjVF0mGaQZZT+dJS4niQ9NByRXVWRyPVgJjQgT6nu8TtB9s/q/A4vHDGSwl6lDnHw6QgPwpkHUZ41hBl0M2K0B8Pyx/vDkFw02t23Htiiow6Hjk6Qz/kyWR3F2o6qyUj3chxIBqBK08no8yztAdSR1iyea8tpue+E4zzo0oC8j/9bhD4d7j4GhUgHk933/LbHWE0MHem+Aur9I8MUypCas8Kf1ZYoTtOJtBwYu6s9/4K1wo76tVXlgUUicv0CD75ehae30Fx3mCBd86SB8/Awo+qIviM0UlTOzoltSG9rEFycD1l6lpI5iCO6Fa/zDScvrveHO08pC4yWhAayvJIXeg5cuqkvJaIDvPGau9r4HeUj6SPcKAk=", "2fca3bf13640c09f859fbb80e2848e75": "dWByci4OVDze9ENWHFiLDDDpvwNBaXPrbAi3GEJ3o4GHg3/SNEXdp1yyM8Rnt07IzAoJB2O4JVt3t8D9gIZOj4Ry3ue1GI4W14KZYGY9sbyFAAy3TVs/3PNPjEzt1UkIvd0n+3VsI8QnQlYPHhhMozx135sUMYaA45YSSjqpH6Y7fTeMyuB9yQ59ilDsGsKcvH6smOOViniKaviOkwJTFlATsOaVbiUrDwdCJsN25kUEJQj8VG3b4ryANypyUS1FX+hjdwlltOZicTA/o+JEF3NRUYq0h/ZQf5hZA5mL1aFMmh2O1js+Wen51XiqEvRPz2uOcDo92LWP7mG528V0ALPN6SMxOZqiOeBtFLQodTuHtMcg30xvhjyDeLc7xGc70cJbg6Ho2Dz+8LV79Wt750T15fsHRqgBS/YvsIOu6ZXCOAFCzgfJ17p5Ir4WU2G0/NaPxv96B6ZTwMkZHsVSoYrdujKvQXliSi+cBuN7e96/diZRWanjh9tx5vpxZmuGepy5auG+NutrGVwLMCTuvpLrTJdZgcapLJpzBKCDCDbbyvAANg6X9UjwXhMPLzEV1k9fgzZjCIE+BOOU/ll1Js6SgnvwBf2SYW4+Hl71ABi8FAeMnPgElpFF8a1clnzGM+npw/OacmwF2GBgP4W3Ru233ezBcRk02gRQV62kq55iImUWaf0BKPHOkS0eVeDvdrNJ0y1xZOMpYz7hF3ayYpOeb++ApMcz2UvR+/LR/9g+k5rnNQGPHUzQkPCX676GtE/eJGdT4rC9gF7vGk+egrM/6D53onNvCC/GxrcG57pvBNCiibzHMDmqo6Ro6+nibFB+NfUfr9MCLV+Ry1MXxAuwJn3P1+AENPhaeH9KPbYtHOaXEVRFtvM/W13cVKprzXdk4C3UQRgWkhtTqJtu5quiFVe09T9tmf7j7w64+t/2tSk1+hu8MJvSh8V4LqFdEE8rrxCjKE4=", "team": [{"id": 0}, {"id": 1}]}"#.utf8)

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

    func testEveryoneCanPlayWithAllFigures() throws {
        XCTAssertEqual(try JSONDecoder().decode([[String: Int]].self, from: Data(Figure.team(figures).utf8)), [["id": 0], ["id": 1]])
        XCTAssertEqual(Figure.team(Data("{}".utf8)), "[]")
    }

    @MainActor
    func testTheGameStartsWithTheFigureAndTheRecords() {
        XCTAssertEqual(FigureGameView.start("play", look: "{}", team: "[]", records: "best: 12, bestLaps: 25", who: 3, night: true), "play({ look: {}, team: [], who: 3, best: 12, bestLaps: 25, lang: '\(Lang.shared.code)', night: true })")
        XCTAssertTrue(FigureGameView.start("ski", look: nil, team: "[]", records: "times: {}", who: -1, night: false).hasPrefix("ski({ look: null, team: [], who: -1, times: {}, "))
    }

    func testTheAppHasTheFigures() throws {
        let all = try XCTUnwrap(JSONSerialization.jsonObject(with: Figure.shipped) as? [String: Any])
        XCTAssertEqual(all.count, 51)
        XCTAssertEqual((all["team"] as? [Any])?.count, 50)
        for page in ["index", "ski"] { XCTAssertNotNil(Bundle.main.url(forResource: page, withExtension: "html", subdirectory: "figures")) }
    }
}
