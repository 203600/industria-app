package be.industriaapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import be.industriaapp.data.Mexico
import be.industriaapp.t
import kotlinx.coroutines.delay
import kotlin.random.Random

/** What the dice show while they roll. */
private class Tumble(val dice: List<Int>, val angles: List<Float>)

@Composable
fun MexicoScreen(names: List<String>, game: Mexico, onNames: (List<String>) -> Unit, onGame: (Mexico) -> Unit, onBack: () -> Unit) {
    fun player(index: Int) = playerName(names, index)
    /** Changing the names during a game. Before it, the fields are always there. */
    var naming by remember { mutableStateOf(false) }
    var rolling by remember { mutableStateOf(false) }
    var tumble by remember { mutableStateOf<Tumble?>(null) }
    val haptics = LocalHapticFeedback.current
    val roll = { if (game.canThrow) rolling = true }

    OnShake(roll)
    LaunchedEffect(rolling) {
        if (!rolling) return@LaunchedEffect
        repeat(11) {
            tumble = Tumble(List(2) { Random.nextInt(1, 7) }, List(2) { Random.nextInt(-40, 41).toFloat() })
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            // Slower and slower, like real dice.
            delay(35L + 9 * it)
        }
        tumble = null
        onGame(game.roll())
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        rolling = false
    }

    Column(Modifier.fillMaxSize()) {
        ReaderBar("Mexico", null, onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Color(0xFF14532D)).padding(vertical = 24.dp, horizontal = 12.dp),
                Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally,
            ) {
                val title = when {
                    game.finished && game.losers.size == 1 -> t("${player(game.losers[0])} loses this round", "${player(game.losers[0])} verliest deze ronde", "${player(game.losers[0])} perd cette manche")
                    game.finished -> t("These players lose this round: ", "Deze spelers verliezen deze ronde: ", "Ces joueurs perdent cette manche : ") + game.losers.joinToString { player(it) }
                    else -> player(game.turn)
                }
                Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    repeat(2) { die ->
                        val kept = game.kept == die
                        val moving = tumble?.takeIf { !kept }
                        Die(
                            moving?.dice?.get(die) ?: game.dice[die], moving?.angles?.get(die) ?: 0f, kept,
                            Modifier.clickable(enabled = game.canKeep && !rolling) { onGame(game.keep(die)) },
                        )
                    }
                }
                Text(
                    when {
                        rolling || (game.throws == 0 && !game.finished) -> " "
                        game.finished -> if (Mexico.MEXICO in game.scores.values) t("Someone threw Mexico, so it counts double.", "Iemand gooide Mexico, dus het telt dubbel.", "Quelqu'un a fait Mexico, donc ça compte double.") else " "
                        else -> Mexico.label(Mexico.score(game.dice))
                    },
                    color = Color.White, style = if (game.finished) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                )
                Text(
                    when {
                        game.finished -> " "
                        game.canKeep -> t("Tap a die to keep it. Throw ${game.throws} of ${game.limit}", "Tik op een steen om die te laten liggen. Worp ${game.throws} van ${game.limit}", "Touche un dé pour le garder. Lancer ${game.throws} sur ${game.limit}")
                        game.canThrow -> t("Shake your phone. You may throw ${game.limit} times.", "Schud je gsm. Je mag ${game.limit} keer gooien.", "Secoue ton téléphone. Tu peux lancer ${game.limit} fois.")
                        else -> t("That was your last throw", "Dat was je laatste worp", "C'était ton dernier lancer")
                    },
                    color = Color.White, textAlign = TextAlign.Center,
                )
            }
            if (game.finished) {
                Button({ onGame(game.newRound()) }, Modifier.fillMaxWidth()) { Text(t("Next round", "Volgende ronde", "Manche suivante")) }
            } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(roll, Modifier.weight(1f), enabled = game.canThrow && !rolling, colors = ButtonDefaults.buttonColors(LogoRed, Color.White)) { Text(t("Throw", "Gooien", "Lancer")) }
                Button({ onGame(game.next()) }, Modifier.weight(1f), enabled = game.throws > 0 && !rolling) { Text(t("Done", "Klaar", "Fini")) }
            }
            Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp), Arrangement.spacedBy(8.dp)) {
                Row {
                    Text(t("Player", "Speler", "Joueur"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    Text(t("This round", "Deze ronde", "Cette manche"), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
                    Text(t("Lost", "Verloren", "Perdu"), Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelLarge)
                }
                repeat(game.players) { index ->
                    val weight = if (index == game.turn && !game.finished) FontWeight.Bold else FontWeight.Normal
                    Row {
                        Text(player(index), Modifier.weight(1f), fontWeight = weight)
                        Text(game.scores[index]?.let(Mexico::label) ?: "–", Modifier.weight(1f), if (index in game.losers) LogoRed else Color.Unspecified, textAlign = TextAlign.Center, fontWeight = weight)
                        Text("${game.lost[index]}", Modifier.weight(1f), textAlign = TextAlign.End, fontWeight = weight)
                    }
                }
            }
            if (game == Mexico(game.lost.map { 0 })) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Number of players", "Aantal spelers", "Nombre de joueurs"), Modifier.weight(1f))
                    Stepper(game.players, 2..12, t("players", "spelers", "joueurs")) { onGame(Mexico(List(it) { 0 })) }
                }
                NameFields(names, game.players, onNames)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton({ onGame(Mexico(game.lost.map { 0 })); naming = false }, Modifier.weight(1f), enabled = !rolling) { Text(t("New game", "Nieuw spel", "Nouvelle partie")) }
                    OutlinedButton({ naming = !naming }, Modifier.weight(1f)) { Text(if (naming) t("Save names", "Namen bewaren", "Enregistrer les noms") else t("Change names", "Namen wijzigen", "Changer les noms")) }
                }
                if (naming) NameFields(names, game.players, onNames)
            }
            Text(
                t(
                    "The highest die counts for ten, so 6 and 4 make 64. Doubles are worth more: 11 is 100 and 66 is 600. 2 and 1 is Mexico and beats everything. Whoever starts decides how often the others may throw. The lowest throw loses. Tied players both lose.",
                    "De hoogste steen telt voor tien, dus 6 en 4 is 64. Dubbels zijn meer waard: 11 is 100 en 66 is 600. 2 en 1 is Mexico en wint van alles. Wie begint, bepaalt hoe vaak de rest mag gooien. De laagste worp verliest. Bij gelijke stand verliezen allebei.",
                    "Le dé le plus haut compte pour dix : 6 et 4 font 64. Les doubles valent plus : 11 vaut 100 et 66 vaut 600. 2 et 1, c'est Mexico, et ça bat tout. Celui qui commence décide combien de fois les autres peuvent lancer. Le plus petit lancer perd. En cas d'égalité, les deux perdent.",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val pips = mapOf(
    1 to listOf(4), 2 to listOf(0, 8), 3 to listOf(0, 4, 8), 4 to listOf(0, 2, 6, 8), 5 to listOf(0, 2, 4, 6, 8), 6 to listOf(0, 2, 3, 5, 6, 8),
)

@Composable
private fun Die(value: Int, angle: Float, kept: Boolean, modifier: Modifier) {
    val state = if (kept) t("Die $value, kept", "Steen $value, blijft liggen", "Dé $value, gardé") else t("Die $value", "Steen $value", "Dé $value")
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(112.dp).rotate(angle).clip(MaterialTheme.shapes.large).then(modifier).semantics { contentDescription = state }) {
            drawRoundRect(if (kept) LogoRed else Color.White, cornerRadius = CornerRadius(22.dp.toPx()))
            pips.getValue(value).forEach { place ->
                val at = Offset(size.width * (0.25f + 0.25f * (place % 3)), size.height * (0.25f + 0.25f * (place / 3)))
                drawCircle(if (kept) Color.White else Navy, 10.dp.toPx(), at)
            }
        }
        Text(if (kept) t("Stays", "Blijft liggen", "Gardé") else " ", color = Color.White)
    }
}
