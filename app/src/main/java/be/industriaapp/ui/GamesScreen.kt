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
import androidx.compose.material.icons.rounded.Style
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.industriaapp.data.PickMode
import be.industriaapp.data.WiezenGame
import be.industriaapp.t
import kotlinx.coroutines.delay

const val PICKER = "picker"
const val WIEZEN = "wiezen"

/** [page] is the open game, or null for the list of games. */
@Composable
fun GamesScreen(wiezen: WiezenGame, onWiezen: (WiezenGame) -> Unit, page: String?, onPage: (String?) -> Unit) {
    if (page != null) BackHandler { onPage(null) }
    when (page) {
        PICKER -> PickerScreen { onPage(null) }
        WIEZEN -> WiezenScreen(wiezen, onWiezen) { onPage(null) }
        else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { ScreenTitle(t("Games", "Spelletjes", "Jeux"), t("For Recup, your kot or a break between classes", "Voor in Recup, op kot of tussen de lessen", "Pour Recup, le kot ou entre deux cours")) }
            item { GameCard(t("Finger picker", "Vingerkiezer", "Doigt au hasard"), t("Everyone puts a finger on the screen, and the app picks someone, makes teams or decides the order.", "Iedereen legt een vinger op het scherm en de app kiest iemand, maakt teams of bepaalt de volgorde.", "Chacun pose un doigt sur l'écran, et l'appli choisit quelqu'un, forme des équipes ou décide de l'ordre."), Icons.Rounded.TouchApp, LogoRed) { onPage(PICKER) } }
            item { GameCard(t("Wiezen", "Wiezen", "Whist (wiezen)"), t("Keeps the score of kleurenwiezen for four players, with your own points.", "Houdt de punten bij van kleurenwiezen met vier, met je eigen puntentelling.", "Compte les points du whist à la couleur à quatre, avec tes propres valeurs."), Icons.Rounded.Style, NavyBright) { onPage(WIEZEN) } }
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

/** How long the fingers have to stay before the app picks. */
private const val PICK_AFTER = 2500L

private class Finger(val at: Offset, val color: Int)

@Composable
fun PickerScreen(onBack: () -> Unit) {
    var mode by rememberSaveable { mutableStateOf(PickMode.ONE) }
    var fingers by remember { mutableStateOf(emptyMap<PointerId, Finger>()) }
    // The fingers at the moment of picking, so that the result stays after they are lifted.
    var picked by remember { mutableStateOf<List<Pair<Finger, Int>>?>(null) }
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()

    LaunchedEffect(fingers.keys, mode) {
        if (picked == null && fingers.size >= mode.minimum) {
            delay(PICK_AFTER)
            picked = mode.pick(fingers.keys).map { (id, number) -> fingers.getValue(id) to number }
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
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
            Modifier.weight(1f).fillMaxWidth().background(Color.Black).testTag("fingers").pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val down = event.changes.filter { it.pressed }
                        // The first new finger after a result starts the next round.
                        if (fingers.isEmpty() && down.isNotEmpty()) picked = null
                        val next = LinkedHashMap<PointerId, Finger>()
                        down.forEach { change ->
                            val used = fingers.filterKeys { it != change.id }.values.map { it.color } + next.values.map { it.color }
                            val color = fingers[change.id]?.color ?: fingerColors.indices.first { it !in used || it == fingerColors.lastIndex }
                            next[change.id] = Finger(change.position, color)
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
                    fingers.values.forEach {
                        drawCircle(fingerColors[it.color], 44.dp.toPx(), it.at)
                        drawCircle(fingerColors[it.color], 60.dp.toPx(), it.at, style = Stroke(6.dp.toPx()))
                    }
                } else {
                    if (mode == PickMode.ONE) drawRect(fingerColors[result.first().first.color].copy(alpha = 0.35f))
                    result.forEach { (finger, number) ->
                        val color = fingerColors[if (mode.teams > 0) number else finger.color]
                        drawCircle(color, 52.dp.toPx(), finger.at)
                        drawCircle(color, 74.dp.toPx(), finger.at, style = Stroke(8.dp.toPx()))
                        if (mode != PickMode.ONE) {
                            // Above the finger, which covers the circle itself.
                            val text = measurer.measure(if (mode.teams > 0) "ABC"[number].toString() else "$number", TextStyle(Color.White, 44.sp, FontWeight.Bold))
                            val x = (finger.at.x - text.size.width / 2).coerceIn(0f, size.width - text.size.width)
                            val above = finger.at.y - 80.dp.toPx() - text.size.height
                            drawText(text, topLeft = Offset(x, if (above > 0) above else finger.at.y + 80.dp.toPx()))
                        }
                    }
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
