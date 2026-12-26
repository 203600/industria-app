package be.industriaapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import be.industriaapp.data.ChessEnd
import be.industriaapp.data.ChessGame
import be.industriaapp.data.ChessMove
import be.industriaapp.data.ChessPosition
import be.industriaapp.data.FourInARow
import be.industriaapp.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Who plays the second colour. */
enum class Opponent {
    PERSON, EASY, HARD;

    val label get() = when (this) {
        PERSON -> t("Two players", "Twee spelers", "Deux joueurs")
        EASY -> t("Phone, easy", "Gsm, makkelijk", "Téléphone, facile")
        HARD -> t("Phone, hard", "Gsm, moeilijk", "Téléphone, difficile")
    }
}

/** What both board games have in common. [turns] is how many turns were played. */
@Composable
private fun BoardPage(
    title: String, status: String, opponent: Opponent, onOpponent: (Opponent) -> Unit, turns: Int, thinking: Boolean,
    onBack: (Int) -> Unit, rules: String, onClose: () -> Unit, board: @Composable ColumnScope.() -> Unit,
) = Column(Modifier.fillMaxSize()) {
    ReaderBar(title, null, onClose)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            Opponent.entries.forEach { FilterChip(opponent == it, { onOpponent(it) }, { Text(it.label) }) }
        }
        Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        board()
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Against the phone, its answer goes back too.
            val back = if (opponent != Opponent.PERSON && turns % 2 == 0) 2 else 1
            OutlinedButton({ onBack(back) }, Modifier.weight(1f), enabled = turns > 0 && !thinking) { Text(t("Take back", "Zet terug", "Annuler")) }
            OutlinedButton({ onBack(turns) }, Modifier.weight(1f), enabled = turns > 0) { Text(t("New game", "Nieuw spel", "Nouvelle partie")) }
        }
        Text(rules, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val thinks get() = t("The phone is thinking…", "De gsm denkt na…", "Le téléphone réfléchit…")

@Composable
fun FourScreen(game: FourInARow, opponent: Opponent, onOpponent: (Opponent) -> Unit, onGame: (FourInARow) -> Unit, onClose: () -> Unit) {
    val phone = opponent != Opponent.PERSON
    val thinking = phone && game.turn == 2 && !game.over
    LaunchedEffect(game, opponent) {
        if (!thinking) return@LaunchedEffect
        // Long enough to see your own disc fall.
        delay(600)
        onGame(game.drop(withContext(Dispatchers.Default) { game.best(if (opponent == Opponent.HARD) 7 else 2) }))
    }
    val red = t("Red", "Rood", "Rouge")
    val white = t("White", "Wit", "Blanc")
    BoardPage(
        t("Four in a row", "Vier op een rij", "Puissance 4"),
        when {
            game.winner == 1 -> if (phone) t("You win!", "Jij wint!", "Tu gagnes !") else t("Red wins!", "Rood wint!", "Rouge gagne !")
            game.winner == 2 -> if (phone) t("The phone wins", "De gsm wint", "Le téléphone gagne") else t("White wins!", "Wit wint!", "Blanc gagne !")
            game.over -> t("The board is full. Nobody wins.", "Het bord is vol. Niemand wint.", "La grille est pleine. Personne ne gagne.")
            thinking -> thinks
            phone -> t("Your turn. You are red.", "Jouw beurt. Jij bent rood.", "À toi. Tu es rouge.")
            game.turn == 1 -> t("Red's turn", "Rood is aan de beurt", "Au tour de Rouge")
            else -> t("White's turn", "Wit is aan de beurt", "Au tour de Blanc")
        },
        opponent, { onOpponent(it); onGame(FourInARow()) }, game.moves.size, thinking, { onGame(FourInARow(game.moves.dropLast(it))) },
        t("Tap a column to drop a disc. Four in a row wins: across, down or slanted.", "Tik op een kolom om een schijf te laten vallen. Vier op een rij wint: naast elkaar, boven elkaar of schuin.", "Touche une colonne pour lâcher un jeton. Quatre alignés gagnent : en ligne, en colonne ou en diagonale."),
        onClose,
    ) {
        val last = game.last
        // How far the newest disc still has to fall, from 1 to 0.
        val fall = remember(game.moves.size) { Animatable(if (last == null) 0f else 1f) }
        LaunchedEffect(fall) { fall.animateTo(0f, tween(320)) }
        Row(Modifier.widthIn(max = 520.dp).fillMaxWidth().aspectRatio(7f / 6).clip(MaterialTheme.shapes.medium).background(NavyBright)) {
            repeat(FourInARow.COLUMNS) { column ->
                val discs = (FourInARow.ROWS - 1 downTo 0).map { game.cells[it * FourInARow.COLUMNS + column] }.filter { it != 0 }.map { if (it == 1) red else white }
                val label = t("Column ${column + 1}", "Kolom ${column + 1}", "Colonne ${column + 1}") + discs.joinToString("") { ", $it" }
                Canvas(
                    Modifier.weight(1f).fillMaxSize().clipToBounds()
                        .clickable(enabled = game.canDrop(column) && !thinking) { onGame(game.drop(column)) }.semantics { contentDescription = label },
                ) {
                    val step = size.height / FourInARow.ROWS
                    val radius = minOf(step, size.width) * 0.41f
                    repeat(FourInARow.ROWS) { row -> drawCircle(Navy, radius, Offset(size.width / 2, step * (row + 0.5f))) }
                    repeat(FourInARow.ROWS) { row ->
                        val place = row * FourInARow.COLUMNS + column
                        val player = game.cells[place]
                        if (player == 0) return@repeat
                        val drop = if (place == last) fall.value * fall.value * (row + 1) * step else 0f
                        val at = Offset(size.width / 2, step * (row + 0.5f) - drop)
                        drawCircle(if (player == 1) LogoRed else Color.White, radius, at)
                        if (place in game.line) drawCircle(if (player == 1) Color.White else LogoRed, radius * 0.55f, at, style = Stroke(radius * 0.2f))
                    }
                }
            }
        }
    }
}

@Composable
fun ChessScreen(game: ChessGame, opponent: Opponent, onOpponent: (Opponent) -> Unit, onGame: (ChessGame) -> Unit, onClose: () -> Unit) {
    val phone = opponent != Opponent.PERSON
    val position = game.position
    val thinking = phone && !position.white && game.end == null
    var chosen by remember(game.played.size) { mutableStateOf<Int?>(null) }
    // Where a pawn goes that has to become another piece first.
    var promoting by remember(game.played.size) { mutableStateOf<Int?>(null) }
    LaunchedEffect(game, opponent) {
        if (!thinking) return@LaunchedEffect
        delay(400)
        onGame(game.play(withContext(Dispatchers.Default) { position.best(if (opponent == Opponent.HARD) 3 else 1) }))
    }
    val targets = position.moves.filter { it.from == chosen }.map { it.to }.toSet()

    BoardPage(
        t("Chess", "Schaken", "Échecs"),
        when (game.end) {
            ChessEnd.MATE -> when {
                phone -> if (position.white) t("Checkmate. The phone wins.", "Schaakmat. De gsm wint.", "Échec et mat. Le téléphone gagne.") else t("Checkmate. You win!", "Schaakmat. Jij wint!", "Échec et mat. Tu gagnes !")
                position.white -> t("Checkmate. Black wins!", "Schaakmat. Zwart wint!", "Échec et mat. Les noirs gagnent !")
                else -> t("Checkmate. White wins!", "Schaakmat. Wit wint!", "Échec et mat. Les blancs gagnent !")
            }
            ChessEnd.STALEMATE -> t("Draw: no move is possible", "Remise: er is geen zet mogelijk", "Nulle : aucun coup possible")
            ChessEnd.TOO_FEW_PIECES -> t("Draw: too few pieces for checkmate", "Remise: te weinig stukken voor schaakmat", "Nulle : trop peu de pièces pour un mat")
            ChessEnd.REPETITION -> t("Draw: the same position came up three times", "Remise: drie keer dezelfde stelling", "Nulle : trois fois la même position")
            ChessEnd.FIFTY_MOVES -> t("Draw: 50 moves without a capture or a pawn move", "Remise: 50 zetten zonder slag of pionzet", "Nulle : 50 coups sans prise ni coup de pion")
            null -> when {
                thinking -> thinks
                phone -> t("Your turn. You are white.", "Jouw beurt. Jij bent wit.", "À toi. Tu as les blancs.")
                position.white -> t("White's turn", "Wit is aan zet", "Aux blancs")
                else -> t("Black's turn", "Zwart is aan zet", "Aux noirs")
            } + if (position.check) t(" Check!", " Schaak!", " Échec !") else ""
        },
        opponent, { onOpponent(it); onGame(ChessGame()) }, game.played.size, thinking, { onGame(game.back(it)) },
        t(
            "Tap a piece and then a dot. Castling works by moving the king two squares.",
            "Tik op een stuk en dan op een stip. Rokeren doe je door de koning twee velden te verzetten.",
            "Touche une pièce, puis un point. Pour roquer, déplace le roi de deux cases.",
        ),
        onClose,
    ) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.small)) {
            repeat(8) { row ->
                Row(Modifier.weight(1f)) {
                    repeat(8) { column ->
                        val square = row * 8 + column
                        val piece = position[square]
                        val mine = piece != 0 && piece > 0 == position.white
                        Square(
                            square, piece, chosen == square, square in targets, game.played.lastOrNull()?.let { square == it.from || square == it.to } == true,
                            position.check && mine && abs(piece) == ChessPosition.KING,
                            Modifier.weight(1f).clickable(enabled = !thinking && game.end == null && (mine || square in targets)) {
                                promoting = null
                                val moves = position.moves.filter { it.from == chosen && it.to == square }
                                when {
                                    moves.size > 1 -> promoting = square
                                    moves.size == 1 -> onGame(game.play(moves[0]))
                                    else -> chosen = if (chosen == square) null else square
                                }
                            },
                        )
                    }
                }
            }
        }
        val from = chosen
        val to = promoting
        if (from != null && to != null) {
            Text(t("What does the pawn become?", "Wat wordt de pion?", "Que devient le pion ?"))
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                ChessPosition.promotions.forEach { TextButton({ onGame(game.play(ChessMove(from, to, it))) }) { Text(name(it).replaceFirstChar(Char::uppercase)) } }
            }
        }
    }
}

private fun name(kind: Int) = when (kind) {
    ChessPosition.PAWN -> t("pawn", "pion", "pion")
    ChessPosition.KNIGHT -> t("knight", "paard", "cavalier")
    ChessPosition.BISHOP -> t("bishop", "loper", "fou")
    ChessPosition.ROOK -> t("rook", "toren", "tour")
    ChessPosition.QUEEN -> t("queen", "dame", "dame")
    else -> t("king", "koning", "roi")
}

@Composable
private fun Square(square: Int, piece: Int, chosen: Boolean, target: Boolean, last: Boolean, check: Boolean, modifier: Modifier) {
    val label = listOfNotNull(
        ChessPosition.name(square),
        if (piece == 0) null else if (piece > 0) t("white ${name(piece)}", "witte ${name(piece)}", "${name(piece)} blanc") else t("black ${name(-piece)}", "zwarte ${name(-piece)}", "${name(-piece)} noir"),
        if (chosen) t("chosen", "gekozen", "choisi") else if (target) t("possible move", "mogelijke zet", "coup possible") else null,
    ).joinToString()
    val dark = (square / 8 + square % 8) % 2 == 1
    val color = when {
        check -> LogoRed
        chosen -> Color(0xFF16A34A)
        last -> if (dark) Color(0xFF5E9E86) else Color(0xFFB5DDC8)
        dark -> Color(0xFF7D95D6)
        else -> Color(0xFFE8ECFB)
    }
    Canvas(modifier.fillMaxSize().background(color).semantics { contentDescription = label }) {
        if (piece != 0) piece(abs(piece), piece > 0)
        if (target) {
            if (piece == 0) drawCircle(Navy.copy(alpha = 0.55f), size.width * 0.16f) else drawCircle(LogoRed, size.width * 0.44f, style = Stroke(size.width * 0.08f))
        }
    }
}

/** The shape of each piece on a field of 100 by 100: polygons, and circles as x, y and radius. BoardGames.swift has the same. */
private class Shape(val polygons: List<String>, val circles: List<Triple<Int, Int, Int>> = emptyList())

private const val FOOT = "22,88 78,88 73,77 27,77"
private const val HORSE = "33,77 36,62 50,48 36,51 27,58 19,50 29,34 39,22 41,11 50,18 63,26 71,42 72,77"
private val shapes = listOf(
    Shape(listOf(FOOT, "42,42 58,42 66,77 34,77"), listOf(Triple(50, 34, 13))),
    Shape(listOf(FOOT, HORSE)),
    Shape(listOf(FOOT, "50,20 65,42 58,56 66,77 34,77 42,56 35,42"), listOf(Triple(50, 17, 6))),
    Shape(listOf(FOOT, "27,18 38,18 38,26 45,26 45,18 55,18 55,26 62,26 62,18 73,18 73,36 64,43 66,77 34,77 36,43 27,36")),
    Shape(listOf(FOOT, "18,30 34,52 35,22 45,48 50,17 55,48 65,22 66,52 82,30 68,77 32,77"), listOf(Triple(18, 28, 5), Triple(35, 20, 5), Triple(50, 14, 5), Triple(65, 20, 5), Triple(82, 28, 5))),
    Shape(listOf(FOOT, "46,8 54,8 54,34 46,34", "38,14 62,14 62,21 38,21", "22,46 32,35 46,38 50,32 54,38 68,35 78,46 67,77 33,77")),
)

private fun points(polygon: String) = polygon.split(' ').map { point -> point.split(',').let { (x, y) -> x.toFloat() to y.toFloat() } }

private fun DrawScope.piece(kind: Int, white: Boolean) {
    val shape = shapes[kind - 1]
    val unit = size.width / 100
    val path = Path().apply {
        shape.polygons.forEach { polygon ->
            points(polygon).forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x * unit, y * unit) else lineTo(x * unit, y * unit) }
            close()
        }
        shape.circles.forEach { (x, y, radius) -> addOval(Rect(Offset(x * unit, y * unit), radius * unit)) }
    }
    // The edge first, so that only the outside of it stays visible.
    drawPath(path, if (white) Navy else Color.White, style = Stroke(9 * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, if (white) Color.White else Color(0xFF111827))
    if (kind == ChessPosition.KNIGHT) drawCircle(if (white) Navy else Color.White, 3.2f * unit, Offset(43 * unit, 31 * unit))
}

val KnightIcon: ImageVector by lazy {
    ImageVector.Builder("Knight", 24.dp, 24.dp, 100f, 100f).apply {
        listOf(FOOT, HORSE).forEach { polygon ->
            path(fill = SolidColor(Color.Black)) {
                points(polygon).forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x, y) else lineTo(x, y) }
                close()
            }
        }
    }.build()
}
