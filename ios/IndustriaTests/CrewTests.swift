import XCTest
@testable import Industria

/// The pages have the structure of the real ones, with other shifts and rewards.
final class CrewTests: XCTestCase {
    func testReadsPlacesAndPointsOfShifts() throws {
        func read(_ places: String) throws -> [OpenShift] {
            try CrewParser.shifts("""
            <main><article class="shifts-mobile-card card mb-2"><div class="card-body"><div class="small text-muted mb-1">Example activity</div>
            <h2 class="h6 mb-1">Set up</h2><p class="small">Put 1/2 of the tables ready</p><p class="small mb-1">09/02/2027 10:00 – 11:00</p>
            <p>\(places)</p><button>Details</button></div></article></main>
            """, id: 76)
        }
        func shift(_ taken: Int, _ points: Int?) -> OpenShift {
            OpenShift(title: "Set up", start: leuvenDate(2027, 2, 9, 10)!, end: leuvenDate(2027, 2, 9, 11), activity: "Example activity", activityId: 76,
                      description: "Put 1/2 of the tables ready", taken: taken, places: 2, points: points)
        }
        XCTAssertEqual(try read("0/2 · 1 pt"), [shift(0, 1)])
        XCTAssertEqual(try read("2/2"), [shift(2, nil)])
        XCTAssertEqual(try read("2/2").first?.free, 0)
        XCTAssertEqual(try read(""), [])
    }

    func testReadsRewardsCheapestFirst() throws {
        func card(_ title: String, _ points: String) -> String {
            """
            <div class="card h-100 reward-card"><div class="card-body d-flex flex-column"><div class="reward-card__heading">
            <h2 class="h6 reward-card__title mb-0">\(title)</h2><span class="reward-card__points-badge">\(points)</span></div>
            <p class="small text-muted">About \(title)</p><a class="btn" href="mailto:x@example.org">Aanvragen</a></div></div>
            """
        }
        let page = "<main><span>11</span>" + card("Shirt", "20") + card("Token", "1") + card("Broken", "") + "</main>"
        XCTAssertEqual(try CrewParser.rewards(page), [Reward(title: "Token", description: "About Token", points: 1), Reward(title: "Shirt", description: "About Shirt", points: 20)])
    }

    func testTellsOnlyAboutNewUpdates() {
        let now = leuvenDate(2027, 2, 9, 8)!
        func update(_ id: String, days: Double = 0, read: Bool = false) -> ToledoUpdate {
            ToledoUpdate(id: id, title: id, course: "", courseCode: nil, kind: .other, posted: now.addingTimeInterval(-days * 86_400 - 60), read: read)
        }
        let updates = [update("known"), update("new"), update("old", days: 3), update("read", read: true)]
        XCTAssertEqual(ToledoNews.fresh(updates, known: ["known"], now: now).map(\.id), ["new"])
        XCTAssertEqual(ToledoNews.fresh(updates, known: nil, now: now), [])
    }
}
