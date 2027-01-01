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

    func testPoepenScoresAndRounds() throws {
        var game = PoepenGame(names: ["", "", ""], most: 3)
        XCTAssertEqual(game.cards, [1, 2, 3, 2, 1])
        XCTAssertEqual(PoepenGame.cards(3, down: true), [3, 2, 1, 1, 2, 3])
        XCTAssertEqual(game.score(PoepenRound(bids: [0, 2, 2, 0], won: [0, 2, 4, 4])), [10, 14, -4, -8])
        XCTAssertEqual(game.order, [1, 2, 0])
        XCTAssertFalse(game.allowed([0, 1, 0]))
        game.started = true
        game.bids = [1, 1, 0]
        game.finish([0, 1, 0])
        XCTAssertEqual(game.totals, [-2, 12, 10])
        XCTAssertEqual([game.dealer, game.hand], [1, 2])
        var playing = game
        playing.bids = [0, 0, 1]
        XCTAssertEqual(PoepenGame.read(try JSONEncoder().encode(playing)), playing)
        playing.undo()
        XCTAssertEqual(playing, game)
        playing.undo()
        XCTAssertEqual(playing.bids, [1, 1, 0])
        for _ in 0..<4 {
            game.bids = [0, 0, 0]
            game.finish([game.hand, 0, 0])
        }
        XCTAssertTrue(game.finished)
        var large = PoepenGame(most: 12)
        large.resize(8)
        XCTAssertEqual(large.most, 6)
        XCTAssertEqual(PoepenGame.read(Data("broken".utf8)), PoepenGame())
    }

    func testMexicoScores() {
        XCTAssertEqual([31, 32, 41, 65, 11, 66, 21].map { Mexico.score([$0 % 10, $0 / 10]) }, [31, 32, 41, 65, 100, 600, Mexico.mexico])
    }

    func testMexicoRound() {
        func turn(_ game: inout Mexico, _ dice: [Int]) {
            game.roll()
            game.dice = dice
            game.next()
        }
        var game = Mexico(lost: [0, 0, 0])
        game.next()
        XCTAssertEqual(game, Mexico(lost: [0, 0, 0]))
        game.roll()
        game.dice = [4, 2]
        game.keep(0)
        game.roll()
        XCTAssertEqual(game.dice[0], 4)
        game.dice = [4, 3]
        game.next()
        // The first player threw twice, so nobody may throw a third time.
        XCTAssertEqual([game.turn, game.limit, game.throwsDone], [1, 2, 0])
        turn(&game, [1, 2])
        XCTAssertEqual(game.limit, 2)
        turn(&game, [1, 3])
        XCTAssertEqual(game.losers, [2])
        XCTAssertEqual(game.lost, [0, 0, 2])
        game.newRound()
        XCTAssertEqual(game, Mexico(lost: [0, 0, 2], turn: 2))
        // After a Mexico by the first player, the next one sets the number of throws.
        var lead = Mexico(lost: [0, 0, 0])
        turn(&lead, [2, 1])
        XCTAssertEqual(lead.limit, 3)
        turn(&lead, [6, 5])
        XCTAssertEqual(lead.limit, 1)
    }

    func testUndercoverRolesAndEnd() {
        for _ in 0..<50 {
            let game = Undercover.start((0..<7).map { "P\($0)" }, undercovers: 2, white: true)
            XCTAssertEqual([Role.civilian, .undercover, .mrWhite].map { role in game.roles.filter { $0 == role }.count }, [4, 2, 1])
            XCTAssertNotEqual(game.word, game.undercoverWord)
        }
        let start = Undercover(names: ["A", "B", "C", "D"], roles: [.civilian, .undercover, .civilian, .civilian], word: "a", undercoverWord: "b")
        XCTAssertNil(start.civiliansWon)
        var game = start
        game.voteOut(1)
        XCTAssertEqual(game.civiliansWon, true)
        game = start
        game.voteOut(0)
        XCTAssertNil(game.civiliansWon)
        game.voteOut(2)
        XCTAssertEqual(game.civiliansWon, false)
        // The civilians are always the majority at the start.
        for players in 3...12 {
            for white in [false, true] where !white || players >= 5 {
                let others = Undercover.most(players, white: white) + (white ? 1 : 0)
                XCTAssertGreaterThan(players - others, others)
            }
        }
        XCTAssertTrue(Undercover.words.count >= 50 && Undercover.words.allSatisfy { $0.0 != $0.1 })
    }

    func testBombGoesOffInTime() {
        for _ in 0..<200 { XCTAssertTrue((15...50).contains(Bomb.fuse())) }
        XCTAssertEqual([0.0, 30, 60].map(Bomb.pause), [1, 0.5, 0.28])
        let all = Bomb.categories
        XCTAssertEqual(Set(all).count, all.count)
        XCTAssertEqual(Bomb.category(Set(all.dropLast())), all.last)
        XCTAssertTrue(all.contains(Bomb.category(Set(all))))
    }

    func testPimpampet() {
        let all = Pimpampet.questions
        XCTAssertEqual(Set(all).count, all.count)
        XCTAssertEqual(Pimpampet.question(Set(all.dropLast())), all.last)
        for _ in 0..<200 { XCTAssertNotEqual(Pimpampet.letter(after: "B"), "B") }
        var game = Pimpampet(["A", "B"])
        let question = game.question
        game.letter = "K"
        game.give(1)
        XCTAssertEqual(game.cards, [0, 1])
        XCTAssertNil(game.letter)
        XCTAssertEqual(game.lastLetter, "K")
        XCTAssertNotEqual(game.question, question)
        // A wrong tap gives the same question and letter back.
        game.undo()
        XCTAssertEqual(game.cards, [0, 0])
        XCTAssertEqual(game.question, question)
        XCTAssertEqual(game.letter, "K")
        game.give(nil)
        XCTAssertEqual(game.cards, [0, 0])
        for _ in 0..<9 { game.give(1) }
        XCTAssertNil(game.winner)
        game.give(1)
        XCTAssertEqual(game.winner, 1)
        game.again()
        XCTAssertEqual(game.cards, [0, 0])
        XCTAssertTrue(game.before.isEmpty)
    }

    func testCircleOfDeath() {
        XCTAssertEqual(Set(CircleGame.rules.map(\.title)).count, 13)
        var game = CircleGame(["A", "B", "C"])
        XCTAssertEqual(Set(game.circle).count, 52)
        func take(_ rank: Int) { game.take(game.circle.firstIndex { $0?.rank == rank }!) }
        take(5)
        take(8)
        game.note("with C")
        take(5)
        XCTAssertEqual([game.turn, game.drawer, game.circle.filter { $0 != nil }.count], [0, 2, 49])
        XCTAssertEqual(game.masters, [5: 2])
        XCTAssertEqual(Array(game.notes.values), [CircleGame.Note(player: 1, text: "with C")])
        // Nothing happens where a card is gone.
        let before = game
        game.take(game.circle.firstIndex { $0 == nil }!)
        XCTAssertEqual(game, before)
        for _ in 0..<3 { take(13) }
        XCTAssertFalse(game.lastKing)
        take(13)
        XCTAssertTrue(game.lastKing)
        for _ in 0..<60 { game.takeAny() }
        XCTAssertTrue(game.empty)
        // The top is the first card, and a quarter further is the fourteenth.
        let full = CircleGame(["A", "B"]).circle
        XCTAssertEqual(CircleView.place(CGPoint(x: 165, y: 20), 330, full), 0)
        XCTAssertEqual(CircleView.place(CGPoint(x: 310, y: 165), 330, full), 13)
        XCTAssertNil(CircleView.place(CGPoint(x: 165, y: 165), 330, full))
    }
}
