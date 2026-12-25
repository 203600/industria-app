import XCTest
@testable import Industria

final class GamesTests: XCTestCase {
    private func score(_ bid: Bid, _ level: Int, _ players: [Int], tricks: Int = 0, won: Set<Int> = [], doubled: Bool = false) -> [Int] {
        WiezenRound(bid: bid, level: level, players: players, tricks: tricks, won: won, doubled: doubled).score([:])
    }

    func testPairs() {
        XCTAssertEqual(score(.ask, 8, [0, 1], tricks: 8), [8, 8, -8, -8])
        XCTAssertEqual(score(.ask, 9, [0, 2], tricks: 10), [14, -14, 14, -14])
        XCTAssertEqual(score(.ask, 8, [0, 1], tricks: 6), [-14, -14, 14, 14])
        XCTAssertEqual(score(.troel, 0, [0, 1], tricks: 13), [30, 30, -30, -30])
        XCTAssertEqual(score(.troel, 0, [0, 1]), [-16, -16, 16, 16])
    }

    func testAloneAndMisere() {
        XCTAssertEqual(score(.solo, 6, [0], tricks: 7), [15, -5, -5, -5])
        XCTAssertEqual(score(.solo, 6, [1], tricks: 5), [5, -15, 5, 5])
        XCTAssertEqual(score(.abondance, 9, [0], won: [0], doubled: true), [60, -20, -20, -20])
        XCTAssertEqual(score(.slim, 0, [0]), [-180, 60, 60, 60])
        XCTAssertEqual(score(.smallMisere, 0, [0, 1], won: [0, 1]), [12, 12, -12, -12])
        XCTAssertEqual(score(.smallMisere, 0, [0, 1], won: [0]), [24, -24, 0, 0])
    }

    /// The examples from Stay & Play's rules.
    func testPlainWiezen() {
        func first(_ bid: Bid, _ tricks: Int) -> Int {
            WiezenRound(bid: bid, level: 0, players: bid.side == .pair ? [0, 1] : [0], tricks: tricks, kind: .plain).score([:])[0]
        }
        XCTAssertEqual([8, 10, 13, 7, 6].map { first(.ask, $0) }, [2, 4, 14, -6, -8])
        XCTAssertEqual([5, 7, 4, 3].map { first(.solo, $0) }, [6, 12, -12, -18])
        XCTAssertEqual(first(.troel, 13), 28)
        XCTAssertEqual(WiezenRound(bid: .abondance, level: 9, players: [0], won: [0], kind: .plain).score([:]), [15, -5, -5, -5])
        for kind in WiezenKind.allCases {
            let labels = WiezenRound.defaults(kind).map { WiezenRound.label($0.key) }
            XCTAssertEqual(Set(labels).count, labels.count)
            XCTAssertTrue(WiezenRound.defaults(kind).allSatisfy { WiezenRound.label($0.key) != $0.key })
        }
    }

    func testKeepsTheGame() throws {
        let round = WiezenRound(bid: .piccolo, level: 0, players: [0, 3], tricks: 8, won: [3], doubled: true)
        let game = WiezenGame(names: ["An", "", "Cas", "D"], rounds: [round], points: ["piccolo": 5])
        XCTAssertEqual(WiezenGame.read(try JSONEncoder().encode(game)), game)
        XCTAssertEqual(WiezenGame.read(Data("broken".utf8)), WiezenGame())
    }

    func testPicksFingers() {
        let five = Array(1...5)
        XCTAssertEqual(PickMode.one.pick(five).count, 1)
        XCTAssertEqual(PickMode.order.pick(five).values.sorted(), five)
        XCTAssertEqual([0, 1].map { team in PickMode.twoTeams.pick(five).values.filter { $0 == team }.count }, [3, 2])
    }
}
