import SwiftUI

/// Who plays the second colour.
enum Opponent: CaseIterable {
    case person, easy, hard

    var label: String {
        switch self {
        case .person: return t("Two players", "Twee spelers", "Deux joueurs")
        case .easy: return t("Phone, easy", "Gsm, makkelijk", "Tél., facile")
        case .hard: return t("Phone, hard", "Gsm, moeilijk", "Tél., difficile")
        }
    }
}

private var thinks: String { t("The phone is thinking…", "De gsm denkt na…", "Le téléphone réfléchit…") }

/// When this changes, a new turn starts and the phone may have to play.
private struct Turn: Hashable {
    let played: Int
    let opponent: Opponent
}

/// What both board games have in common. `turns` is how many turns were played.
private struct BoardPage<Board: View>: View {
    let title: String
    let status: String
    @Binding var opponent: Opponent
    let turns: Int
    let thinking: Bool
    let takeBack: (Int) -> Void
    let restart: () -> Void
    let rules: String
    @ViewBuilder let board: Board

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                Picker(t("Opponent", "Tegenstander", "Adversaire"), selection: $opponent) {
                    ForEach(Opponent.allCases, id: \.self) { Text($0.label) }
                }
                .pickerStyle(.segmented)
                Text(status).font(.title3.bold()).multilineTextAlignment(.center)
                board.frame(maxWidth: 520)
                HStack(spacing: 10) {
                    // Against the phone, its answer goes back too.
                    button(t("Take back", "Zet terug", "Annuler")) { takeBack(opponent != .person && turns % 2 == 0 ? 2 : 1) }
                        .disabled(turns == 0 || thinking)
                    button(t("New game", "Nieuw spel", "Nouvelle partie"), restart).disabled(turns == 0)
                }
                Text(rules).foregroundStyle(.secondary).frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(16)
        }
        .background(Color.page)
        .navigationTitle(title).navigationBarTitleDisplayMode(.inline)
        .onChange(of: opponent) { restart() }
    }

    private func button(_ label: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) { Text(label).frame(maxWidth: .infinity) }.buttonStyle(.bordered).controlSize(.large)
    }
}

struct FourView: View {
    @Environment(AppModel.self) private var model

    private var game: FourInARow { model.four }
    private var phone: Bool { model.fourOpponent != .person }
    private var thinking: Bool { phone && game.turn == 2 && !game.over }

    private var status: String {
        if game.winner == 1 { return phone ? t("You win!", "Jij wint!", "Tu gagnes !") : t("Red wins!", "Rood wint!", "Rouge gagne !") }
        if game.winner == 2 { return phone ? t("The phone wins", "De gsm wint", "Le téléphone gagne") : t("White wins!", "Wit wint!", "Blanc gagne !") }
        if game.over { return t("The board is full. Nobody wins.", "Het bord is vol. Niemand wint.", "La grille est pleine. Personne ne gagne.") }
        if thinking { return thinks }
        if phone { return t("Your turn. You are red.", "Jouw beurt. Jij bent rood.", "À toi. Tu es rouge.") }
        return game.turn == 1 ? t("Red's turn", "Rood is aan de beurt", "Au tour de Rouge") : t("White's turn", "Wit is aan de beurt", "Au tour de Blanc")
    }

    var body: some View {
        @Bindable var model = model
        BoardPage(
            title: t("Four in a row", "Vier op een rij", "Puissance 4"), status: status, opponent: $model.fourOpponent,
            turns: game.moves.count, thinking: thinking, takeBack: { model.four.takeBack($0) }, restart: { model.four = FourInARow() },
            rules: t("Tap a column to drop a disc. Four in a row wins: across, down or slanted.", "Tik op een kolom om een schijf te laten vallen. Vier op een rij wint: naast elkaar, boven elkaar of schuin.", "Touche une colonne pour lâcher un jeton. Quatre alignés gagnent : en ligne, en colonne ou en diagonale.")
        ) {
            board
        }
        .task(id: Turn(played: game.moves.count, opponent: model.fourOpponent)) {
            guard thinking else { return }
            // Long enough to see your own disc fall.
            guard (try? await Task.sleep(for: .milliseconds(600))) != nil else { return }
            let game = self.game, depth = model.fourOpponent == .hard ? 7 : 2
            let column = await Task.detached { game.best(depth) }.value
            if !Task.isCancelled { drop(column) }
        }
    }

    private var board: some View {
        GeometryReader { area in
            HStack(spacing: 0) {
                ForEach(0..<FourInARow.columns, id: \.self) { index in column(index, area.size.width / 7) }
            }
        }
        .aspectRatio(CGFloat(7) / 6, contentMode: .fit)
        .background(Color.navyBright).clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private func drop(_ column: Int) { withAnimation(.easeIn(duration: 0.32)) { model.four.drop(column) } }

    private func place(_ row: Int, _ column: Int, _ step: CGFloat) -> some View {
        let place = row * FourInARow.columns + column
        let player = game.cells[place]
        let disc: Color = player == 1 ? .logoRed : .white
        let ring: Color = player == 1 ? .white : .logoRed
        let height = step * CGFloat(row + 1)
        return ZStack {
            Circle().fill(Color.navy)
            if player != 0 {
                Circle().fill(disc)
                    .overlay {
                        if game.line.contains(place) { Circle().stroke(ring, lineWidth: step * 0.08).padding(step * 0.18) }
                    }
                    .transition(.asymmetric(insertion: .offset(y: -height), removal: .identity))
            }
        }
        .padding(step * 0.09).frame(width: step, height: step)
    }

    private func column(_ column: Int, _ step: CGFloat) -> some View {
        let places: [Int] = (0..<FourInARow.rows).reversed().map { game.cells[$0 * FourInARow.columns + column] }
        let discs: [String] = places.filter { $0 != 0 }.map { $0 == 1 ? t("Red", "Rood", "Rouge") : t("White", "Wit", "Blanc") }
        let label = [t("Column \(column + 1)", "Kolom \(column + 1)", "Colonne \(column + 1)")] + discs
        return Button { drop(column) } label: {
            VStack(spacing: 0) {
                ForEach(0..<FourInARow.rows, id: \.self) { row in
                    place(row, column, step)
                }
            }
            .contentShape(Rectangle()).clipped()
        }
        .buttonStyle(.plain).disabled(!game.canDrop(column) || thinking)
        .accessibilityLabel(label.joined(separator: ", "))
    }
}

struct ChessView: View {
    @Environment(AppModel.self) private var model
    @State private var chosen: Int?
    /// Where a pawn goes that has to become another piece first.
    @State private var promoting: Int?

    private var game: ChessGame { model.chess }
    private var phone: Bool { model.chessOpponent != .person }
    private var thinking: Bool { phone && !game.position.white && game.end == nil }

    private var status: String {
        let white = game.position.white
        switch game.end {
        case .mate:
            if phone { return white ? t("Checkmate. The phone wins.", "Schaakmat. De gsm wint.", "Échec et mat. Le téléphone gagne.") : t("Checkmate. You win!", "Schaakmat. Jij wint!", "Échec et mat. Tu gagnes !") }
            return white ? t("Checkmate. Black wins!", "Schaakmat. Zwart wint!", "Échec et mat. Les noirs gagnent !") : t("Checkmate. White wins!", "Schaakmat. Wit wint!", "Échec et mat. Les blancs gagnent !")
        case .stalemate: return t("Draw: no move is possible", "Remise: er is geen zet mogelijk", "Nulle : aucun coup possible")
        case .tooFewPieces: return t("Draw: too few pieces for checkmate", "Remise: te weinig stukken voor schaakmat", "Nulle : trop peu de pièces pour un mat")
        case .repetition: return t("Draw: the same position came up three times", "Remise: drie keer dezelfde stelling", "Nulle : trois fois la même position")
        case .fiftyMoves: return t("Draw: 50 moves without a capture or a pawn move", "Remise: 50 zetten zonder slag of pionzet", "Nulle : 50 coups sans prise ni coup de pion")
        case nil:
            let turn: String
            if thinking {
                turn = thinks
            } else if phone {
                turn = t("Your turn. You are white.", "Jouw beurt. Jij bent wit.", "À toi. Tu as les blancs.")
            } else {
                turn = white ? t("White's turn", "Wit is aan zet", "Aux blancs") : t("Black's turn", "Zwart is aan zet", "Aux noirs")
            }
            return turn + (game.position.check ? t(" Check!", " Schaak!", " Échec !") : "")
        }
    }

    var body: some View {
        @Bindable var model = model
        BoardPage(
            title: t("Chess", "Schaken", "Échecs"), status: status, opponent: $model.chessOpponent,
            turns: game.played.count, thinking: thinking, takeBack: { model.chess.takeBack($0) }, restart: { model.chess = ChessGame() },
            rules: t("Tap a piece and then a dot. Castling works by moving the king two squares.",
                     "Tik op een stuk en dan op een stip. Rokeren doe je door de koning twee velden te verzetten.",
                     "Touche une pièce, puis un point. Pour roquer, déplace le roi de deux cases.")
        ) {
            VStack(spacing: 14) {
                board
                if let from = chosen, let to = promoting {
                    Text(t("What does the pawn become?", "Wat wordt de pion?", "Que devient le pion ?"))
                    HStack(spacing: 18) {
                        ForEach(ChessPiece.promotions, id: \.self) { piece in
                            Button(Self.name(piece).capitalized) { play(ChessMove(from: from, to: to, promotion: piece)) }
                        }
                    }
                }
            }
        }
        .onChange(of: game.played.count) { (chosen, promoting) = (nil, nil) }
        .task(id: Turn(played: game.played.count, opponent: model.chessOpponent)) {
            guard thinking else { return }
            guard (try? await Task.sleep(for: .milliseconds(400))) != nil else { return }
            let position = game.position, depth = model.chessOpponent == .hard ? 3 : 1
            let move = await Task.detached { position.best(depth) }.value
            if let move, !Task.isCancelled { model.chess.play(move) }
        }
    }

    private func play(_ move: ChessMove) { model.chess.play(move) }

    private var board: some View {
        let targets = Set(game.moves.filter { $0.from == chosen }.map(\.to))
        let check = game.position.check
        return VStack(spacing: 0) {
            ForEach(0..<8, id: \.self) { row in
                HStack(spacing: 0) {
                    ForEach(0..<8, id: \.self) { column in square(row * 8 + column, targets.contains(row * 8 + column), check) }
                }
            }
        }
        .aspectRatio(1, contentMode: .fit).clipShape(RoundedRectangle(cornerRadius: 8))
    }

    private func tap(_ square: Int) {
        promoting = nil
        let moves = game.moves.filter { $0.from == chosen && $0.to == square }
        if moves.count > 1 { promoting = square } else if let move = moves.first { play(move) } else { chosen = chosen == square ? nil : square }
    }

    private func square(_ square: Int, _ target: Bool, _ check: Bool) -> some View {
        let piece = game.position.cells[square], kind = abs(piece)
        let mine = piece != 0 && (piece > 0) == game.position.white
        let dark = (square / 8 + square % 8) % 2 == 1
        let last = game.played.last.map { $0.from == square || $0.to == square } ?? false
        var color = Color(hex: dark ? 0x7D95D6 : 0xE8ECFB)
        if check && mine && kind == ChessPiece.king {
            color = .logoRed
        } else if chosen == square {
            color = Color(hex: 0x16A34A)
        } else if last {
            color = Color(hex: dark ? 0x5E9E86 : 0xB5DDC8)
        }
        var label = [ChessPosition.name(square)]
        if piece != 0 { label.append(piece > 0 ? t("white \(Self.name(kind))", "witte \(Self.name(kind))", "\(Self.name(kind)) blanc") : t("black \(Self.name(kind))", "zwarte \(Self.name(kind))", "\(Self.name(kind)) noir")) }
        if chosen == square { label.append(t("chosen", "gekozen", "choisi")) } else if target { label.append(t("possible move", "mogelijke zet", "coup possible")) }
        let field = color
        return Button { tap(square) } label: {
            Canvas { context, size in
                if piece != 0 { ChessDrawing.draw(&context, size.width / 100, kind, white: piece > 0) }
                if target {
                    let radius = size.width * (piece == 0 ? 0.16 : 0.44)
                    let circle = Path(ellipseIn: CGRect(x: size.width / 2 - radius, y: size.height / 2 - radius, width: radius * 2, height: radius * 2))
                    if piece == 0 { context.fill(circle, with: .color(.navy.opacity(0.55))) } else { context.stroke(circle, with: .color(.logoRed), lineWidth: size.width * 0.08) }
                }
            }
            .background(field).contentShape(Rectangle())
        }
        .buttonStyle(.plain).disabled(thinking || game.end != nil || !(mine || target))
        .accessibilityLabel(label.joined(separator: ", "))
    }

    private static func name(_ kind: Int) -> String {
        switch kind {
        case ChessPiece.pawn: return t("pawn", "pion", "pion")
        case ChessPiece.knight: return t("knight", "paard", "cavalier")
        case ChessPiece.bishop: return t("bishop", "loper", "fou")
        case ChessPiece.rook: return t("rook", "toren", "tour")
        case ChessPiece.queen: return t("queen", "dame", "dame")
        default: return t("king", "koning", "roi")
        }
    }
}

/// The shape of each piece on a field of 100 by 100: polygons, and circles as x, y and radius. BoardGames.kt has the same.
private enum ChessDrawing {
    private static let foot = "22,88 78,88 73,77 27,77"
    private static let shapes: [(polygons: [String], circles: [(Double, Double, Double)])] = [
        ([foot, "42,42 58,42 66,77 34,77"], [(50, 34, 13)]),
        ([foot, "33,77 36,62 50,48 36,51 27,58 19,50 29,34 39,22 41,11 50,18 63,26 71,42 72,77"], []),
        ([foot, "50,20 65,42 58,56 66,77 34,77 42,56 35,42"], [(50, 17, 6)]),
        ([foot, "27,18 38,18 38,26 45,26 45,18 55,18 55,26 62,26 62,18 73,18 73,36 64,43 66,77 34,77 36,43 27,36"], []),
        ([foot, "18,30 34,52 35,22 45,48 50,17 55,48 65,22 66,52 82,30 68,77 32,77"], [(18, 28, 5), (35, 20, 5), (50, 14, 5), (65, 20, 5), (82, 28, 5)]),
        ([foot, "46,8 54,8 54,34 46,34", "38,14 62,14 62,21 38,21", "22,46 32,35 46,38 50,32 54,38 68,35 78,46 67,77 33,77"], []),
    ]
    private static let paths: [Path] = shapes.map { shape in
        Path { path in
            for polygon in shape.polygons {
                path.addLines(polygon.split(separator: " ").map { point in
                    let numbers = point.split(separator: ",").compactMap { Double($0) }
                    return CGPoint(x: numbers[0], y: numbers[1])
                })
                path.closeSubpath()
            }
            for (x, y, radius) in shape.circles { path.addEllipse(in: CGRect(x: x - radius, y: y - radius, width: radius * 2, height: radius * 2)) }
        }
    }

    static func draw(_ context: inout GraphicsContext, _ unit: Double, _ kind: Int, white: Bool) {
        let path = paths[kind - 1].applying(CGAffineTransform(scaleX: unit, y: unit))
        // The edge first, so that only the outside of it stays visible.
        context.stroke(path, with: .color(white ? .navy : .white), style: StrokeStyle(lineWidth: 9 * unit, lineCap: .round, lineJoin: .round))
        context.fill(path, with: .color(white ? .white : Color(hex: 0x111827)))
        if kind == ChessPiece.knight {
            context.fill(Path(ellipseIn: CGRect(x: 39.8 * unit, y: 27.8 * unit, width: 6.4 * unit, height: 6.4 * unit)), with: .color(white ? .navy : .white))
        }
    }
}
