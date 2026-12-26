import XCTest
@testable import Industria

final class BoardGamesTests: XCTestCase {
    /// Counts every way the next `depth` turns can go. The right numbers are known for these positions.
    private func count(_ position: ChessPosition, _ depth: Int) -> Int {
        let moves = position.moves()
        return depth == 1 ? moves.count : moves.reduce(0) { $0 + count(position.play($1), depth - 1) }
    }

    func testKnowsEveryChessMove() {
        XCTAssertEqual(count(ChessGame().position, 3), 8902)
        // Castling, taking in passing, promotion and pinned pieces.
        XCTAssertEqual(count(ChessPosition("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq -"), 2), 2039)
        XCTAssertEqual(count(ChessPosition("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - -"), 4), 43238)
        XCTAssertEqual(count(ChessPosition("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq -"), 3), 9467)
        XCTAssertEqual(count(ChessPosition("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ -"), 3), 62379)
    }

    private func play(_ moves: [String]) -> ChessGame {
        moves.reduce(into: ChessGame()) { game, name in
            game.play(game.moves.first { ChessPosition.name($0.from) + ChessPosition.name($0.to) == name }!)
        }
    }

    func testSeesHowAChessGameEnds() {
        var mate = play(["f2f3", "e7e5", "g2g4", "d8h4"])
        XCTAssertEqual(mate.end, .mate)
        mate.takeBack(1)
        XCTAssertNil(mate.end)
        let around = ["g1f3", "g8f6", "f3g1", "f6g8"]
        XCTAssertNil(play(around).end)
        XCTAssertEqual(play(around + around).end, .repetition)
        XCTAssertEqual(ChessGame(ChessPosition("7k/5Q2/6K1/8/8/8/8/8 b - -")).end, .stalemate)
        XCTAssertEqual(ChessGame(ChessPosition("7k/8/6K1/8/8/8/8/6N1 b - -")).end, .tooFewPieces)
    }

    func testPlaysChess() {
        // Mate in one, and a queen that is free to take.
        XCTAssertEqual(ChessPosition("6k1/5ppp/8/8/8/8/5PPP/R5K1 w - -").best(3), ChessMove(from: 56, to: 0))
        XCTAssertEqual(ChessPosition("4k3/8/8/4q3/8/8/8/4R1K1 w - -").best(1), ChessMove(from: 60, to: 28))
    }

    func testPlaysFourInARow() {
        let won = FourInARow([0, 1, 0, 1, 0, 1, 0])
        XCTAssertEqual(won.winner, 1)
        XCTAssertEqual(won.line, [14, 21, 28, 35])
        XCTAssertFalse(won.canDrop(3))
        XCTAssertEqual(FourInARow([6, 0, 1, 1, 2, 2, 3, 2, 3, 3, 5, 3]).winner, 2)
        // Wins when it can, and otherwise stops the other.
        XCTAssertEqual(FourInARow([0, 1, 0, 1, 0, 1]).best(2), 0)
        XCTAssertEqual(FourInARow([0, 1, 0, 1, 0]).best(2), 0)
    }
}
