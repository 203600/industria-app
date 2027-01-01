package be.industriaapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.industriaapp.data.CircleGame
import be.industriaapp.data.CircleRule
import be.industriaapp.data.PlayingCard
import be.industriaapp.t
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

/** [changed] are the rules that the student wrote, by the rank of the card. */
@Composable
fun CircleScreen(
    names: List<String>, game: CircleGame?, changed: Map<Int, CircleRule>, onNames: (List<String>) -> Unit, onGame: (CircleGame?) -> Unit,
    onRules: (Map<Int, CircleRule>) -> Unit, onBack: () -> Unit,
) {
    KeepScreenOn(game != null)
    val usual = CircleGame.rules
    val rules = usual.indices.map { changed[it + 1] ?: usual[it] }
    fun start() = onGame(CircleGame.start(playerNames(names)))
    Column(Modifier.fillMaxSize()) {
        ReaderBar(CIRCLE_NAME, null, onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp)) {
            if (game == null) {
                Text(t(
                    "Put a cup in the middle. In turn, take a card from the circle and do what it says. It works just as well with water or soft drinks, and anyone may skip a drink.",
                    "Zet een beker in het midden. Trek om de beurt een kaart uit de cirkel en doe wat erop staat. Het werkt even goed met water of fris, en iedereen mag een slok overslaan.",
                    "Posez une coupe au milieu. Chacun à son tour tire une carte du cercle et fait ce qu'elle dit. Ça marche aussi bien avec de l'eau ou un soft, et chacun peut passer une gorgée.",
                ))
                PlayerNames(names, 2..16, onNames) { Button(::start, Modifier.fillMaxWidth()) { Text(t("Start", "Starten", "Commencer")) } }
                Rules(rules, usual, changed, onRules)
            } else {
                Play(game, rules, onGame, ::start)
            }
        }
    }
}

@Composable
private fun Rules(rules: List<CircleRule>, usual: List<CircleRule>, changed: Map<Int, CircleRule>, onRules: (Map<Int, CircleRule>) -> Unit) {
    var editing by remember { mutableStateOf<Int?>(null) }
    Text(t("Rules", "Regels", "Règles"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
    Text(t("Do you play it differently? Tap a card to change its rule.", "Spelen jullie het anders? Tik op een kaart om de regel aan te passen.", "Vous jouez autrement ? Touchez une carte pour changer sa règle."), color = MaterialTheme.colorScheme.onSurfaceVariant)
    rules.forEachIndexed { i, rule ->
        if (i == editing) EditRule(i + 1, rule, changed[i + 1] != null, { editing = null }) {
            // An empty rule, or the usual one, goes back to the usual one.
            onRules(if (it == null || it.title.isEmpty() || it == usual[i]) changed - (i + 1) else changed + (i + 1 to it))
            editing = null
        } else Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { editing = i }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(PlayingCard.name(i + 1), Modifier.width(44.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Column(Modifier.weight(1f)) {
                Text(rule.title, fontWeight = FontWeight.Bold)
                Text(rule.text, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** [onRule] gets null for the usual rule. */
@Composable
private fun EditRule(rank: Int, rule: CircleRule, changed: Boolean, onCancel: () -> Unit, onRule: (CircleRule?) -> Unit) {
    var title by remember { mutableStateOf(rule.title) }
    var text by remember { mutableStateOf(rule.text) }
    Card {
        Column(Modifier.padding(14.dp), Arrangement.spacedBy(10.dp)) {
            val name = PlayingCard.name(rank)
            Text(t("Rule for $name", "Regel voor $name", "Règle pour $name"), fontWeight = FontWeight.Bold)
            OutlinedTextField(title, { title = it.take(30) }, Modifier.fillMaxWidth(), label = { Text(t("Name", "Naam", "Nom")) }, singleLine = true)
            OutlinedTextField(text, { text = it.take(200) }, Modifier.fillMaxWidth(), label = { Text(t("What to do", "Wat te doen", "Que faire")) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ onRule(CircleRule(title.trim(), text.trim())) }) { Text(t("Save", "Bewaren", "Enregistrer")) }
                if (changed) TextButton({ onRule(null) }) { Text(t("Usual rule", "Gewone regel", "Règle habituelle")) }
                else TextButton(onCancel) { Text(t("Cancel", "Annuleren", "Annuler")) }
            }
        }
    }
}

@Composable
private fun Play(game: CircleGame, rules: List<CircleRule>, onGame: (CircleGame?) -> Unit, onAgain: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    fun go(next: CircleGame) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onGame(next)
    }
    val empty = game.circle.all { it == null }
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        Circle(game) { go(game.take(it)) }
        if (game.card == null) Cup(game.kings) else CardFace(game.card)
    }
    val card = game.card
    if (card != null) {
        val rule = rules[card.rank - 1]
        Card(colors = CardDefaults.cardColors(if (game.lastKing) LogoRed else NavyBright, Color.White)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                Text(game.names[game.drawer])
                Text(rule.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(rule.text, textAlign = TextAlign.Center)
                if (card.rank == CircleGame.KING) Text(t("King ${game.kings} of 4", "Koning ${game.kings} van 4", "Roi ${game.kings} sur 4"), fontWeight = FontWeight.Bold)
            }
        }
        if (card.rank in CircleGame.NOTED) OutlinedTextField(
            game.notes[card]?.second.orEmpty(), { onGame(game.note(it.take(80))) }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium,
            label = { Text(t("Write it down to remember it", "Schrijf het op om het te onthouden", "Note-le pour t'en souvenir")) },
        )
    }
    val next = game.names[game.turn]
    if (!empty) Button({ go(game.takeAny()) }, Modifier.fillMaxWidth()) { Text(t("$next takes a card", "$next trekt een kaart", "$next tire une carte")) }
    if (empty || game.kings == 4) OutlinedButton(onAgain, Modifier.fillMaxWidth()) { Text(t("Play again", "Nog eens", "Rejouer")) }
    val now = game.masters.toSortedMap().map { (rank, player) -> rules[rank - 1].title to game.names[player] } +
        game.notes.filter { it.value.second.isNotBlank() }.map { (card, note) -> rules[card.rank - 1].title to "${game.names[note.first]}, ${note.second.trim()}" }
    if (now.isNotEmpty()) {
        Text(t("Still counts", "Geldt nog", "Toujours valable"), style = MaterialTheme.typography.titleMedium)
        now.forEach { (title, text) -> Text("$title: $text") }
    }
    TextButton({ onGame(null) }) { Text(t("Stop this game", "Dit spel stoppen", "Arrêter cette partie")) }
}

/** The cards that are left, face down around the middle. A tap takes the one under the finger. */
@Composable
private fun Circle(game: CircleGame, onTake: (Int) -> Unit) {
    val now by rememberUpdatedState(game)
    val take by rememberUpdatedState(onTake)
    Canvas(Modifier.size(330.dp).testTag("circle").pointerInput(Unit) {
        detectTapGestures { at ->
            val from = at - Offset(size.width / 2f, size.height / 2f)
            if (from.getDistance() < size.width * 0.3f) return@detectTapGestures
            val count = now.circle.size
            val place = (atan2(from.y, from.x) / (2 * PI) + 0.25).mod(1.0) * count
            fun far(i: Int) = abs(i - place).let { minOf(it, count - it) }
            // A gap doesn't count, unless the next card is so close that the finger meant that one.
            now.circle.indices.filter { now.circle[it] != null }.minByOrNull(::far)?.takeIf { far(it) < 2 }?.let(take)
        }
    }) {
        val card = Size(size.width * 0.105f, size.width * 0.155f)
        game.circle.forEachIndexed { i, there ->
            if (there != null) rotate(360f * i / game.circle.size) { back(Offset(center.x - card.width / 2, size.width * 0.02f), card) }
        }
    }
}

private fun DrawScope.back(at: Offset, card: Size) {
    val round = CornerRadius(card.width * 0.16f)
    drawRoundRect(Color.White, at, card, round)
    val edge = card.width * 0.1f
    drawRoundRect(LogoRed, at + Offset(edge, edge), Size(card.width - 2 * edge, card.height - 2 * edge), CornerRadius(card.width * 0.08f))
    drawRoundRect(Color(0xFF64748B), at, card, round, style = Stroke(card.width * 0.03f))
}

@Composable
private fun CardFace(card: PlayingCard) {
    val color = if (card.red) LogoRed else Color(0xFF18181B)
    Box(Modifier.size(124.dp, 174.dp).background(Color.White, RoundedCornerShape(14.dp)).border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(14.dp)).testTag("card")) {
        Text(PlayingCard.name(card.rank) + "\n" + card.sign, Modifier.padding(start = 10.dp, top = 6.dp), color, 20.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp, textAlign = TextAlign.Center)
        Text(card.sign, Modifier.align(Alignment.Center), color, 72.sp)
    }
}

/** The cup in the middle, fuller with each king. */
@Composable
private fun Cup(kings: Int) = Canvas(Modifier.size(110.dp)) {
    val w = size.width
    val cup = Path().apply { moveTo(w * 0.18f, w * 0.1f); lineTo(w * 0.82f, w * 0.1f); lineTo(w * 0.7f, w * 0.92f); lineTo(w * 0.3f, w * 0.92f); close() }
    drawPath(cup, Color(0x3394A3B8))
    clipPath(cup) { drawRect(NavyBright, Offset(0f, w * (0.92f - 0.19f * kings)), Size(w, w)) }
    drawPath(cup, Color(0xFF64748B), style = Stroke(w * 0.04f))
}
