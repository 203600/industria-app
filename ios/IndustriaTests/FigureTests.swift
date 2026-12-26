import XCTest
@testable import Industria

final class FigureTests: XCTestCase {
    /// Made by avatars/seal.mjs for the made-up Test Person and Second Runner.
    private let figures = Data(#"{"162c39a7ea39034207f6fe26a2babf46": "WLTv7XoIvfafeiGXwsCGtod9k8T9Qq2axQtJY/TJc4fI1tTESPdGsj0e10EqaWbLShzyALOuJKi1cXBs2ZiSzh5ZVr/kxsCispO5GkWLzVOWsWaikh/GNS1hywoAbZZMoTY6nZEE8c6nmtkZC/SDayk2UODVv3HIYnAlEN9enefLuygxDYTLdKJs3l/6UBsh2piLI3YTkJ07VPcCkS7cS6ZpiFv788H6eZdX3eEFQkRB9Wcd+iIf+F+Ollqalo1Ta96BqAOzAbbJGPfYGpICwJJCHP0A3YO0yflke7K/WRwQjMYshN7zs41Fe7emoj8UGxVj8IBRYQIujAnh7+zii0WKmFkknbOlarYuW4pZtrBT+eLsijrUi1P/A8+v0WGPsejsEmlPwTiVhplrSBTYuXJGWtcDYy1JgrgCv1qBJd6KDC6p9BU3NAAMYiDxnohIE2M8/UPIX+9JAbIXo5ZwAIgjKst3R4puA4Psd4Db/H/LTL8f1Stfxvi/tpjTxsrXQ9hOmZzxsCwQ2pMMjSC4iMJEBX0WyfV4+B3URu84AMnuRUUMIDR0iF6xyOJ6N0tWwAxF0WPEHZAHxw3XvX8SBNYWjVF0mGaQZZT+dJS4niQ9NByRXVWRyPVgJjQgT6nu8TtB9s/q/A4vHDGSwl6lDnHw6QgPwpkHUZ41hBl0M2K0B8Pyx/vDkFw02t23Htiiow6Hjk6Qz/kyWR3F2o6qyUj3chxIBqBK08no8yztAdSR1iyea8tpue+E4zzo0oC8j/9bhD4d7j4GhUgHk933/LbHWE0MHem+Aur9I8MUypCas8Kf1ZYoTtOJtBwYu6s9/4K1wo76tVXlgUUicv0CD75ehae30Fx3mCBd86SB8/Awo+qIviM0UlTOzoltSG9rEFycD1l6lpI5iCO6Fa/zDScvrveHO08pC4yWhAayvJIXeg5cuqkvJaIDvPGau9r4HeUj6SPcKAk=", "2fca3bf13640c09f859fbb80e2848e75": "dWByci4OVDze9ENWHFiLDDDpvwNBaXPrbAi3GEJ3o4GHg3/SNEXdp1yyM8Rnt07IzAoJB2O4JVt3t8D9gIZOj4Ry3ue1GI4W14KZYGY9sbyFAAy3TVs/3PNPjEzt1UkIvd0n+3VsI8QnQlYPHhhMozx135sUMYaA45YSSjqpH6Y7fTeMyuB9yQ59ilDsGsKcvH6smOOViniKaviOkwJTFlATsOaVbiUrDwdCJsN25kUEJQj8VG3b4ryANypyUS1FX+hjdwlltOZicTA/o+JEF3NRUYq0h/ZQf5hZA5mL1aFMmh2O1js+Wen51XiqEvRPz2uOcDo92LWP7mG528V0ALPN6SMxOZqiOeBtFLQodTuHtMcg30xvhjyDeLc7xGc70cJbg6Ho2Dz+8LV79Wt750T15fsHRqgBS/YvsIOu6ZXCOAFCzgfJ17p5Ir4WU2G0/NaPxv96B6ZTwMkZHsVSoYrdujKvQXliSi+cBuN7e96/diZRWanjh9tx5vpxZmuGepy5auG+NutrGVwLMCTuvpLrTJdZgcapLJpzBKCDCDbbyvAANg6X9UjwXhMPLzEV1k9fgzZjCIE+BOOU/ll1Js6SgnvwBf2SYW4+Hl71ABi8FAeMnPgElpFF8a1clnzGM+npw/OacmwF2GBgP4W3Ru233ezBcRk02gRQV62kq55iImUWaf0BKPHOkS0eVeDvdrNJ0y1xZOMpYz7hF3ayYpOeb++ApMcz2UvR+/LR/9g+k5rnNQGPHUzQkPCX676GtE/eJGdT4rC9gF7vGk+egrM/6D53onNvCC/GxrcG57pvBNCiibzHMDmqo6Ro6+nibFB+NfUfr9MCLV+Ry1MXxAuwJn3P1+AENPhaeH9KPbYtHOaXEVRFtvM/W13cVKprzXdk4C3UQRgWkhtTqJtu5quiFVe09T9tmf7j7w64+t/2tSk1+hu8MJvSh8V4LqFdEE8rrxCjKE4=", "team": "/tsTcmuq2Nn5ZbMGM/1yVkLFpxstZW1v0Iom+eUdFFhKb51A8dvsQrKeb/bP+aOK75Eai8eulFtzHh4mE4uD0eILKAPCZsyMNohCnsO9IxwXV30p0T8Pbp2ypwt0uZNkqoiQkyLB1rlzyChU+7EIaepe+Wysy4j9qP0npjloBHMJA1rLKMa5gR45PcYvySLPYOFyb68TH/d39ENCnFMrx0Y6zg1tLwhgzWo6VmcehDY1PNihzyJ32GCp3nasjkblWttbIjmDst4zP+DJ6ldxJah8CMWtHZkOeHO7lgR9eZV7W4R2UwLNCxMFskfJbkr7Jv+5K9ruZFbcdyN9/Cx/T5Zda23J8zHi6zWVKYF4UDxHKGxPevRX+ZAI5UkVkxUypW9FcEl4Gg=="}"#.utf8)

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

    func testOnlySomeoneWithAFigureCanOpenAllOfThem() throws {
        let look = try XCTUnwrap(Figure.of(page("Second", "Runner"), figures: figures))
        let team = try XCTUnwrap(Figure.team(look, figures: figures))
        XCTAssertTrue(team.contains("#4e3323") && team.contains("#17130f"))
        XCTAssertNil(Figure.team("{}", figures: figures))
        XCTAssertNil(Figure.team(look, figures: Data("{}".utf8)))
        // The key of another file.
        XCTAssertNil(Figure.team("{\"team\": \"\(String(repeating: "A", count: 43))=\"}", figures: figures))
    }

    @MainActor
    func testTheGameStartsWithTheFigureAndTheRecords() {
        XCTAssertEqual(RunView.start(look: "{}", team: nil, best: 12, laps: 25, night: true), "play({ look: {}, team: [], best: 12, bestLaps: 25, lang: '\(Lang.shared.code)', night: true })")
    }

    func testTheAppHasTheFigures() throws {
        XCTAssertEqual(try JSONDecoder().decode([String: Data].self, from: Figure.shipped).count, 46)
        XCTAssertNotNil(Bundle.main.url(forResource: "index", withExtension: "html", subdirectory: "figures"))
    }
}
