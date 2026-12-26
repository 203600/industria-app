package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DownhillSkiing
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.industriaapp.data.ChessGame
import be.industriaapp.data.FourInARow
import be.industriaapp.data.Mexico
import be.industriaapp.data.PickMode
import be.industriaapp.data.PoepenGame
import be.industriaapp.data.Undercover
import be.industriaapp.data.WiezenGame
import be.industriaapp.t
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay

const val PICKER = "picker"
const val WIEZEN = "wiezen"

const val POEPEN = "poepen"
const val BOMB = "bomb"
const val MEXICO = "mexico"
const val UNDERCOVER = "undercover"
const val FOUR = "four"
const val CHESS = "chess"
const val RUN = "run"
const val SKI = "ski"

/** Games that go on when the student looks at another tab, but not after the app was closed. */
class GamesState {
    var bombCategories by mutableStateOf(emptySet<String>())
    var mexico by mutableStateOf(Mexico())
    var undercover by mutableStateOf<Undercover?>(null)
    var undercoverSetup by mutableStateOf(UndercoverSetup())
    var four by mutableStateOf(FourInARow())
    var fourOpponent by mutableStateOf(Opponent.PERSON)
    var chess by mutableStateOf(ChessGame())
    var chessOpponent by mutableStateOf(Opponent.PERSON)
}

/** [page] is the open game, or null for the list of games. */
@Composable
fun GamesScreen(
    wiezen: WiezenGame, onWiezen: (WiezenGame) -> Unit, poepen: PoepenGame, onPoepen: (PoepenGame) -> Unit,
    page: String?, games: GamesState, figureGames: Map<String, FigureGame>, onPage: (String?) -> Unit,
) {
    if (page != null) BackHandler { onPage(null) }
    when (page) {
        RUN, SKI -> FigureGameScreen(figureGames.getValue(page)) { onPage(null) }
        PICKER -> PickerScreen { onPage(null) }
        WIEZEN -> WiezenScreen(wiezen, onWiezen) { onPage(null) }
        POEPEN -> PoepenScreen(poepen, onPoepen) { onPage(null) }
        BOMB -> BombScreen(games.bombCategories, { games.bombCategories = it }) { onPage(null) }
        MEXICO -> MexicoScreen(games.mexico, { games.mexico = it }) { onPage(null) }
        UNDERCOVER -> UndercoverScreen(games.undercoverSetup, games.undercover, { games.undercoverSetup = it }, { games.undercover = it }) { onPage(null) }
        FOUR -> FourScreen(games.four, games.fourOpponent, { games.fourOpponent = it }, { games.four = it }) { onPage(null) }
        CHESS -> ChessScreen(games.chess, games.chessOpponent, { games.chessOpponent = it }, { games.chess = it }) { onPage(null) }
        else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { ScreenTitle(t("Games", "Spelletjes", "Jeux"), t("For Recup, your kot or a break between classes", "Voor in Recup, op kot of tussen de lessen", "Pour Recup, le kot ou entre deux cours")) }
            item { GameCard(SKI_NAME, t("Ski or snowboard down the real slopes of Les Sybelles as someone from the praesidium.", "Ski of snowboard van de echte pistes van Les Sybelles als iemand van het praesidium.", "Dévale les vraies pistes des Sybelles à ski ou en snowboard avec quelqu'un du praesidium."), Icons.Rounded.DownhillSkiing, NavyBright) { onPage(SKI) } }
            item { GameCard(RUN_NAME, t("Run up the spiral or in the 24-hour run as someone from the praesidium, and dodge everything.", "Ren de spiraal op of in de 24 urenloop als iemand van het praesidium, en ontwijk alles.", "Cours dans la spirale ou aux 24 heures avec quelqu'un du praesidium, et évite tout."), Icons.AutoMirrored.Rounded.DirectionsRun, LogoRed) { onPage(RUN) } }
            item { GameCard(t("Finger picker", "Vingerkiezer", "Doigt au hasard"), t("Everyone puts a finger on the screen, and the app picks someone, makes teams or decides the order.", "Iedereen legt een vinger op het scherm en de app kiest iemand, maakt teams of bepaalt de volgorde.", "Chacun pose un doigt sur l'écran, et l'appli choisit quelqu'un, forme des équipes ou décide de l'ordre."), Icons.Rounded.TouchApp, LogoRed) { onPage(PICKER) } }
            item { GameCard(t("Wiezen", "Wiezen", "Whist (wiezen)"), t("Keeps the score of kleurenwiezen or plain wiezen, with your own points.", "Houdt de punten bij van kleurenwiezen of gewoon wiezen, met je eigen puntentelling.", "Compte les points du whist à la couleur ou classique, avec tes propres valeurs."), Icons.Rounded.Style, NavyBright) { onPage(WIEZEN) } }
            item { GameCard(t("Oh Hell", "Boerenbridge", "L'ascenseur"), t("Say how many tricks you will win. The app keeps the score.", "Zeg hoeveel slagen je gaat halen. De app houdt de punten bij.", "Annonce combien de plis tu vas faire. L'appli compte les points."), Icons.Rounded.FormatListNumbered, LogoRed) { onPage(POEPEN) } }
            item { GameCard("Mexico", t("Shake your phone to throw two dice, and keep one if you like.", "Schud je gsm om twee dobbelstenen te gooien, en laat er een liggen als je wilt.", "Secoue ton téléphone pour lancer deux dés, et garde-en un si tu veux."), Icons.Rounded.Casino, Color(0xFF14532D)) { onPage(MEXICO) } }
            item { GameCard(t("Ticking bomb", "Tikkende bom", "Bombe à retardement"), t("Name something from the category and pass the phone on before it goes off.", "Noem iets uit de categorie en geef de gsm door voor de bom ontploft.", "Cite quelque chose de la catégorie et passe le téléphone avant l'explosion."), Icons.Rounded.Timer, Color(0xFF18181B)) { onPage(BOMB) } }
            item { GameCard("Undercover", t("Everyone has the same word, except one. Find out who.", "Iedereen heeft hetzelfde woord, behalve één persoon. Zoek uit wie.", "Tout le monde a le même mot, sauf une personne. Trouve qui."), Icons.Rounded.TheaterComedy, Color(0xFF6D28D9)) { onPage(UNDERCOVER) } }
            item { GameCard(t("Four in a row", "Vier op een rij", "Puissance 4"), t("With two on one phone, or against the phone.", "Met twee op één gsm, of tegen de gsm.", "À deux sur un téléphone, ou contre lui."), Icons.Rounded.Apps, NavyBright) { onPage(FOUR) } }
            item { GameCard(t("Chess", "Schaken", "Échecs"), t("With two on one phone, or against the phone.", "Met twee op één gsm, of tegen de gsm.", "À deux sur un téléphone, ou contre lui."), KnightIcon, Color(0xFF111827)) { onPage(CHESS) } }
        }
    }
}

@Composable
private fun GameCard(title: String, text: String, icon: ImageVector, color: Color, onClick: () -> Unit) =
    Card(onClick, colors = CardDefaults.cardColors(color, Color.White)) {
        Row(Modifier.fillMaxWidth().padding(20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, Modifier.size(40.dp))
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(text)
            }
        }
    }

private val fingerColors = listOf(
    0xFFD23850, 0xFF3B66E0, 0xFF16A34A, 0xFFDB2777, 0xFF0D9488, 0xFF9333EA, 0xFF64748B, 0xFF0284C7, 0xFF65A30D, 0xFFE0DE4C,
).map { Color(it) }

/** The pauses between the ticks before the app picks, shorter and shorter. */
private val ticks = listOf(500L, 450, 400, 350, 300, 200, 150, 100, 50)
private val pickAfter = ticks.sum()

/** How long the result moves before it stands still. */
private const val BURST = 900L

private class Finger(val at: Offset, val color: Int, val since: Long)

private class Picked(val fingers: Map<PointerId, Finger>, val numbers: Map<PointerId, Int>, val at: Long)

/** From 0 to 1 while [from] turns into [from] + [length], quick at first. */
private fun ease(now: Long, from: Long, length: Long) = 1 - (1 - ((now - from).toFloat() / length).coerceIn(0f, 1f)).pow(3)

@Composable
fun PickerScreen(onBack: () -> Unit) {
    var mode by rememberSaveable { mutableStateOf(PickMode.ONE) }
    var fingers by remember { mutableStateOf(emptyMap<PointerId, Finger>()) }
    // The fingers at the moment of picking, so that the result stays after they are lifted.
    var picked by remember { mutableStateOf<Picked?>(null) }
    // The time of the frame on screen, which only runs while something moves.
    var now by remember { mutableLongStateOf(0L) }
    var countingSince by remember { mutableStateOf<Long?>(null) }
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()

    LaunchedEffect(fingers.isEmpty(), picked) {
        while (fingers.isNotEmpty() || picked.let { it != null && now < it.at + BURST }) withFrameMillis { now = it }
    }
    LaunchedEffect(fingers.keys, mode) {
        countingSince = null
        if (picked != null || fingers.size < mode.minimum) return@LaunchedEffect
        countingSince = withFrameMillis { it }
        ticks.forEach {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            delay(it)
        }
        picked = Picked(fingers, mode.pick(fingers.keys), withFrameMillis { it })
        countingSince = null
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Column(Modifier.fillMaxSize()) {
        ReaderBar(t("Finger picker", "Vingerkiezer", "Doigt au hasard"), null, onBack)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
            PickMode.entries.forEach {
                FilterChip(mode == it, { mode = it; picked = null }, label = {
                    Text(when (it) {
                        PickMode.ONE -> t("One person", "Eén persoon", "Une personne")
                        PickMode.ORDER -> t("Order", "Volgorde", "Ordre")
                        else -> t("${it.teams} teams", "${it.teams} teams", "${it.teams} équipes")
                    })
                })
            }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color.Black).testTag("fingers").pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val down = event.changes.filter { it.pressed }
                        // The first new finger after a result starts the next round.
                        if (fingers.isEmpty() && down.isNotEmpty()) picked = null
                        val next = LinkedHashMap<PointerId, Finger>()
                        down.forEach { change ->
                            val before = fingers[change.id]
                            val used = fingers.filterKeys { it != change.id }.values.map { it.color } + next.values.map { it.color }
                            val color = before?.color ?: fingerColors.indices.first { it !in used || it == fingerColors.lastIndex }
                            next[change.id] = Finger(change.position, color, before?.since ?: change.uptimeMillis)
                            change.consume()
                        }
                        fingers = next
                    }
                }
            },
            Alignment.Center,
        ) {
            val result = picked
            Canvas(Modifier.fillMaxSize()) {
                if (result == null) {
                    val progress = countingSince?.let { ((now - it).toFloat() / pickAfter).coerceIn(0f, 1f) } ?: 0f
                    fingers.values.forEach { waiting(it, now, progress) }
                } else {
                    result(result, mode, now, measurer)
                }
            }
            if (fingers.isEmpty() && result == null) {
                Text(
                    t("Everyone puts one finger here and holds it still", "Iedereen legt hier één vinger en houdt die stil", "Chacun pose un doigt ici et ne bouge plus"),
                    Modifier.padding(32.dp), Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge,
                )
            } else if (fingers.isEmpty()) {
                Text(
                    t("Touch the screen to go again", "Raak het scherm aan om opnieuw te kiezen", "Touche l'écran pour recommencer"),
                    Modifier.align(Alignment.BottomCenter).padding(24.dp), Color.White,
                )
            }
        }
    }
}

/** A finger that waits: it pops up, sends out waves and beats faster while its ring fills up. */
private fun DrawScope.waiting(finger: Finger, now: Long, progress: Float) {
    val color = fingerColors[finger.color]
    val age = (now - finger.since).coerceAtLeast(0)
    val grow = ease(age, 0, 300)
    // The square makes the beat speed up towards the end.
    val beat = 1 + (0.04f + 0.10f * progress) * sin(age / 160f + 28f * progress * progress)
    val shake = 5.dp.toPx() * ((progress - 0.6f) / 0.4f).coerceAtLeast(0f)
    val at = finger.at + Offset(shake * sin(now / 13f + finger.color), shake * cos(now / 11f + finger.color))
    val wave = age % 1200 / 1200f
    drawCircle(color.copy(alpha = 0.5f * (1 - wave)), (50 + 60 * wave).dp.toPx() * grow, at, style = Stroke(3.dp.toPx()))
    drawCircle(color, 44.dp.toPx() * grow * beat, at)
    val ring = 62.dp.toPx() * grow
    drawCircle(color.copy(alpha = 0.35f), ring, at, style = Stroke(8.dp.toPx()))
    if (progress > 0) drawArc(
        Color.White, -90f, 360 * progress, false, at - Offset(ring, ring), Size(ring * 2, ring * 2), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round),
    )
}

private fun DrawScope.result(result: Picked, mode: PickMode, now: Long, measurer: TextMeasurer) {
    val burst = ease(now, result.at, BURST)
    // Whoever isn't picked shrinks away.
    (result.fingers - result.numbers.keys).values.forEach { drawCircle(fingerColors[it.color], 44.dp.toPx() * (1 - ease(now, result.at, 350)), it.at) }
    result.numbers.forEach { (id, number) ->
        val finger = result.fingers.getValue(id)
        val color = if (mode.teams > 0) lerp(fingerColors[finger.color], fingerColors[number], burst) else fingerColors[finger.color]
        val alone = mode == PickMode.ONE
        // One winner's colour floods the screen.
        if (alone) drawCircle(color, size.maxDimension * 1.3f * burst, finger.at)
        val spark = if (alone) Color.White else color
        if (burst < 1) repeat(12) {
            val angle = it * PI.toFloat() / 6
            drawCircle(spark.copy(alpha = 1 - burst), 7.dp.toPx() * (1 - burst / 2), finger.at + Offset(cos(angle), sin(angle)) * ((60 + 110 * burst).dp.toPx()))
        }
        // Grows past its size first and then settles.
        val pop = 1 + 0.35f * sin(burst * PI.toFloat())
        drawCircle(spark, 52.dp.toPx() * pop, finger.at)
        drawCircle(spark, 74.dp.toPx() * pop, finger.at, style = Stroke(8.dp.toPx()))
        if (!alone) {
            // Above the finger, which covers the circle itself.
            val text = measurer.measure(if (mode.teams > 0) "ABC"[number].toString() else "$number", TextStyle(Color.White, 44.sp, FontWeight.Bold))
            val x = (finger.at.x - text.size.width / 2).coerceIn(0f, size.width - text.size.width)
            val above = finger.at.y - 80.dp.toPx() - text.size.height
            drawText(text, topLeft = Offset(x, if (above > 0) above else finger.at.y + 80.dp.toPx()), alpha = burst)
        }
    }
}
