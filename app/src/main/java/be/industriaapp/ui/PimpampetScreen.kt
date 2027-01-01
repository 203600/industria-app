package be.industriaapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.industriaapp.data.Pimpampet
import be.industriaapp.t
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun PimpampetScreen(names: List<String>, game: Pimpampet?, onNames: (List<String>) -> Unit, onGame: (Pimpampet?) -> Unit, onBack: () -> Unit) {
    // Everyone thinks for a while without touching the screen.
    KeepScreenOn(game != null)
    Column(Modifier.fillMaxSize()) {
        ReaderBar(PIMPAMPET_NAME, null, onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp)) {
            when {
                game == null -> {
                    Text(t(
                        "Read the question and spin the disc. Whoever first calls out an answer that starts with the letter, gets the card. The first with ${Pimpampet.CARDS} cards wins.",
                        "Lees de vraag voor en draai aan de schijf. Wie het eerst een antwoord roept dat met de letter begint, krijgt de kaart. Wie het eerst ${Pimpampet.CARDS} kaarten heeft, wint.",
                        "Lisez la question et faites tourner le disque. Le premier qui crie une réponse commençant par la lettre reçoit la carte. Le premier à ${Pimpampet.CARDS} cartes gagne.",
                    ))
                    PlayerNames(names, 2..16, onNames) { Button({ onGame(Pimpampet.start(playerNames(names))) }, Modifier.fillMaxWidth()) { Text(t("Start", "Starten", "Commencer")) } }
                }
                game.winner != null -> End(game, onGame)
                else -> Play(game, onGame)
            }
        }
    }
}

private fun player(i: Int) = t("Player ${i + 1}", "Speler ${i + 1}", "Joueur ${i + 1}")

fun playerName(names: List<String>, i: Int) = names.getOrElse(i) { "" }.trim().ifEmpty { player(i) }

fun playerNames(names: List<String>) = names.indices.map { playerName(names, it) }

/** How many play and their names, with [start] in between, so that nobody has to fill in the names first. */
@Composable
fun PlayerNames(names: List<String>, range: IntRange, onNames: (List<String>) -> Unit, start: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(t("Players", "Spelers", "Joueurs"), Modifier.weight(1f))
        Stepper(names.size, range, t("players", "spelers", "joueurs")) { n -> onNames(List(n) { names.getOrElse(it) { "" } }) }
    }
    start()
    NameFields(names, names.size, onNames)
}

/** The names of the first [count] players. */
@Composable
fun NameFields(names: List<String>, count: Int, onNames: (List<String>) -> Unit) = repeat(count) { i ->
    OutlinedTextField(
        names.getOrElse(i) { "" }, { text -> onNames(List(maxOf(names.size, i + 1)) { j -> if (j == i) text.take(16) else names.getOrElse(j) { "" } }) }, Modifier.fillMaxWidth(),
        singleLine = true, label = { Text(player(i)) }, shape = MaterialTheme.shapes.medium,
    )
}

@Composable
private fun Play(game: Pimpampet, onGame: (Pimpampet?) -> Unit) {
    val letters = Pimpampet.letters
    val step = 360f / letters.length
    // How far the disc has turned. The letter at the top counts.
    val turned = remember { Animatable(-step * letters.indexOf(game.letter ?: game.lastLetter ?: letters[0]).coerceAtLeast(0)) }
    var spinning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    fun top() = letters[(-turned.value / step).roundToInt().mod(letters.length)]

    LaunchedEffect(spinning) { if (spinning) snapshotFlow { top() }.collect { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }
    fun spin() {
        spinning = true
        scope.launch {
            val letter = Pimpampet.letter(game.lastLetter)
            val way = (turned.value + step * letters.indexOf(letter)).mod(360f)
            turned.animateTo(turned.value - way - 3 * 360, tween(2600, easing = { 1 - (1 - it) * (1 - it) * (1 - it) }))
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            spinning = false
            onGame(game.copy(letter = letter))
        }
    }

    Card(colors = CardDefaults.cardColors(NavyBright, Color.White)) {
        Text(
            game.question, Modifier.fillMaxWidth().padding(vertical = 26.dp, horizontal = 18.dp),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        )
    }
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        Disc(letters, { turned.value })
        Text(
            if (spinning) top().toString() else game.letter?.toString() ?: "?", Modifier.testTag("letter"),
            color = LogoRed, fontSize = 76.sp, fontWeight = FontWeight.Black,
        )
    }
    if (game.letter == null) Button(::spin, Modifier.fillMaxWidth(), enabled = !spinning) { Text(t("Spin", "Draaien", "Tourner")) }
    else Text(t("Who was first?", "Wie was het eerst?", "Qui était le premier ?"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    game.names.indices.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { i ->
                Button({ onGame(game.give(i)) }, Modifier.weight(1f), enabled = game.letter != null, colors = ButtonDefaults.buttonColors(LogoRed, Color.White)) {
                    Text("${game.names[i]}: ${game.cards[i]}", textAlign = TextAlign.Center)
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    if (!spinning) {
        OutlinedButton({ onGame(game.give(null)) }, Modifier.fillMaxWidth()) { Text(t("Nobody knows, next question", "Niemand weet iets, volgende vraag", "Personne ne sait, question suivante")) }
        Row {
            TextButton({ onGame(null) }) { Text(t("Stop this game", "Dit spel stoppen", "Arrêter cette partie")) }
            Spacer(Modifier.weight(1f))
            Undo(game, onGame)
        }
    }
}

@Composable
private fun Undo(game: Pimpampet, onGame: (Pimpampet?) -> Unit) {
    val before = game.before ?: return
    TextButton({ onGame(before) }) { Text(t("Undo", "Ongedaan maken", "Annuler")) }
}

@Composable
private fun End(game: Pimpampet, onGame: (Pimpampet?) -> Unit) {
    val winner = game.winner ?: return
    Card(colors = CardDefaults.cardColors(LogoRed, Color.White)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 20.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Text(t("Won by", "Gewonnen door", "Gagné par"))
            Text(game.names[winner], style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
    game.names.indices.sortedByDescending { game.cards[it] }.forEach { Text("${game.names[it]}: ${game.cards[it]}") }
    Button({ onGame(game.again()) }, Modifier.fillMaxWidth()) { Text(t("Play again", "Nog eens", "Rejouer")) }
    OutlinedButton({ onGame(null) }, Modifier.fillMaxWidth()) { Text(t("Change the players", "Spelers aanpassen", "Changer les joueurs")) }
    Undo(game, onGame)
}

/** The letters around the edge, with a pointer at the top. Pimpampet's view on iPhone draws the same. */
@Composable
private fun Disc(letters: String, turned: () -> Float) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(Color.White, 17.sp, FontWeight.Bold)
    Canvas(Modifier.size(270.dp)) {
        // Smaller than the canvas, so that the pointer stays off the letter.
        inset(size.width * 0.035f) {
            val r = size.width / 2
            val step = 360f / letters.length
            rotate(turned()) {
                letters.forEachIndexed { i, letter ->
                    // With an odd number of letters, two of the same colour would meet.
                    val color = if (i == letters.lastIndex && i % 2 == 0) Color(0xFF64748B) else if (i % 2 == 0) NavyBright else LogoRed
                    drawArc(color, -90 + step * (i - 0.5f), step + 0.3f, useCenter = true)
                    val text = measurer.measure(letter.toString(), style)
                    rotate(step * i) { drawText(text, topLeft = Offset(r - text.size.width / 2f, r * 0.07f)) }
                }
            }
            drawCircle(Color.White, r * 0.7f)
        }
        val r = size.width / 2
        drawPath(Path().apply { moveTo(r - r * 0.09f, 0f); lineTo(r + r * 0.09f, 0f); lineTo(r, r * 0.11f); close() }, Color(0xFFFACC15))
    }
}
