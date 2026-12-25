package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.industriaapp.data.Bid
import be.industriaapp.data.Side
import be.industriaapp.data.WiezenGame
import be.industriaapp.data.WiezenKind
import be.industriaapp.data.WiezenRound
import be.industriaapp.t

private enum class WiezenPage { SCORE, ADD, POINTS }

private fun signed(points: Int) = if (points > 0) "+$points" else "$points".replace('-', '−')

@Composable
fun WiezenScreen(game: WiezenGame, onGame: (WiezenGame) -> Unit, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(WiezenPage.SCORE) }
    BackHandler(page != WiezenPage.SCORE) { page = WiezenPage.SCORE }
    when (page) {
        WiezenPage.SCORE -> Score(game, onGame, onAdd = { page = WiezenPage.ADD }, onPoints = { page = WiezenPage.POINTS }, onBack)
        WiezenPage.ADD -> AddRound(game, onBack = { page = WiezenPage.SCORE }) {
            onGame(game.copy(rounds = game.rounds + it))
            page = WiezenPage.SCORE
        }
        WiezenPage.POINTS -> Points(game, onGame) { page = WiezenPage.SCORE }
    }
}

@Composable
private fun Score(game: WiezenGame, onGame: (WiezenGame) -> Unit, onAdd: () -> Unit, onPoints: () -> Unit, onBack: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(t("Start a new game?", "Nieuw spel beginnen?", "Commencer une nouvelle partie ?")) },
        text = { Text(t("This clears all rounds. The names and points stay.", "Alle rondes worden gewist. De namen en puntentelling blijven.", "Toutes les manches sont effacées. Les noms et les valeurs restent.")) },
        confirmButton = { TextButton({ onGame(game.copy(rounds = game.rounds - game.shown.toSet())); asking = false }) { Text(t("Clear rounds", "Rondes wissen", "Effacer")) } },
        dismissButton = { TextButton({ asking = false }) { Text(t("Cancel", "Annuleren", "Annuler")) } },
    )
    Column(Modifier.fillMaxSize()) {
        ReaderBar("Wiezen", null, onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    WiezenKind.entries.forEachIndexed { i, kind ->
                        SegmentedButton(game.kind == kind, { onGame(game.copy(kind = kind)) }, SegmentedButtonDefaults.itemShape(i, WiezenKind.entries.size)) { Text(kind.label) }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(banner, Color.White)) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp)) {
                        game.totals.forEachIndexed { player, total ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(game.name(player), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(signed(total), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item { Button(onAdd, Modifier.fillMaxWidth()) { Text(t("Add a round", "Ronde toevoegen", "Ajouter une manche")) } }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onPoints) { Text(t("Names and points", "Namen en punten", "Noms et points")) }
                    if (game.shown.isNotEmpty()) OutlinedButton({ asking = true }) { Text(t("New game", "Nieuw spel", "Nouvelle partie")) }
                }
            }
            if (game.shown.isEmpty()) item { EmptyNote(t("No rounds yet. Tap Names and points first to fill in who plays and to check the points.", "Nog geen rondes. Tik eerst op Namen en punten om in te vullen wie speelt en de punten na te kijken.", "Pas encore de manches. Touche d'abord Noms et points pour indiquer qui joue et vérifier les valeurs.")) }
            items(game.shown.indices.reversed().toList()) { index ->
                RoundCard(game, index) { onGame(game.copy(rounds = game.rounds.filter { it.kind != game.kind } + game.shown.filterIndexed { i, _ -> i != index })) }
            }
        }
    }
}

@Composable
private fun RoundCard(game: WiezenGame, index: Int, onDelete: () -> Unit) {
    val round = game.shown[index]
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val level = if (round.bid.levels(round.kind).isNotEmpty()) " ${round.level}" else if (round.bid.countsTricks(round.kind)) " ${round.tricks}" else ""
                val double = if (round.doubled) " ×2" else ""
                Text("${index + 1}. ${round.bid.label}$level$double: ${round.players.joinToString { game.name(it) }}", Modifier.weight(1f))
                IconButton(onDelete) { Icon(Icons.Rounded.Delete, t("Delete round ${index + 1}", "Ronde ${index + 1} verwijderen", "Supprimer la manche ${index + 1}")) }
            }
            Row(Modifier.padding(end = 8.dp)) {
                round.score(game.points).forEach {
                    Text(signed(it), Modifier.weight(1f), if (it < 0) LogoRed else MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(title: String, options: List<T>, selected: (T) -> Boolean, label: (T) -> String, onClick: (T) -> Unit) = Column {
    Text(title, style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(selected(it), { onClick(it) }, label = { Text(label(it)) }) }
    }
}

@Composable
private fun AddRound(game: WiezenGame, onBack: () -> Unit, onRound: (WiezenRound) -> Unit) {
    val kind = game.kind
    var bid by remember { mutableStateOf(Bid.ASK) }
    var level by remember { mutableIntStateOf(8) }
    var players by remember { mutableStateOf(emptyList<Int>()) }
    var tricks by remember { mutableIntStateOf(8) }
    var won by remember { mutableStateOf(emptySet<Int>()) }
    var doubled by remember { mutableStateOf(false) }

    val round = WiezenRound(bid, level, players.sorted(), tricks, won.intersect(players.toSet()), doubled, kind)
    val complete = players.size == 2 || (players.isNotEmpty() && bid.side != Side.PAIR)
    Column(Modifier.fillMaxSize()) {
        ReaderBar(t("Add a round", "Ronde toevoegen", "Ajouter une manche"), null, onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Choices(t("Bid", "Bod", "Annonce"), Bid.of(kind), { it == bid }, { it.label }) {
                    bid = it
                    level = it.levels(kind).firstOrNull() ?: 0
                    tricks = it.minimum(kind)
                    players = emptyList()
                    won = emptySet()
                }
            }
            if (bid.levels(kind).isNotEmpty()) item {
                Choices(t("Tricks bid", "Geboden slagen", "Plis annoncés"), bid.levels(kind), { it == level }, { "$it" }) { level = it; tricks = it }
            }
            item {
                val title = when (bid.side) {
                    Side.PAIR -> t("Which two played together?", "Welke twee speelden samen?", "Quels deux jouaient ensemble ?")
                    Side.ALONE -> t("Who played?", "Wie speelde?", "Qui jouait ?")
                    Side.EACH -> t("Who bid this? More than one is possible.", "Wie bood dit? Meer dan één kan.", "Qui l'a annoncé ? Plusieurs, c'est possible.")
                }
                Choices(title, (0..3).toList(), { it in players }, game::name) {
                    won = won + it
                    players = when {
                        it in players -> players - it
                        bid.side == Side.ALONE -> listOf(it)
                        bid.side == Side.PAIR -> players.takeLast(1) + it
                        else -> players + it
                    }
                }
            }
            if (bid.countsTricks(kind)) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Tricks won", "Gehaalde slagen", "Plis gagnés"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Stepper(tricks, 0..13, t("tricks", "slagen", "plis")) { tricks = it }
                }
            } else if (bid == Bid.TROEL) item {
                Choices(t("Result", "Resultaat", "Résultat"), listOf(8, 13, 0), { it == tricks }, {
                    when (it) {
                        8 -> t("Made", "Gehaald", "Réussi")
                        13 -> t("All 13 tricks", "Alle 13 slagen", "Les 13 plis")
                        else -> t("Failed", "Niet gehaald", "Raté")
                    }
                }) { tricks = it }
            } else if (players.isNotEmpty()) item {
                Choices(t("Who made it?", "Wie haalde het?", "Qui a réussi ?"), players.sorted(), { it in won }, game::name) { won = if (it in won) won - it else won + it }
            }
            item {
                FilterChip(doubled, { doubled = !doubled }, label = { Text(t("Double points", "Dubbele punten", "Points doublés")) })
            }
        }
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            if (complete) {
                val score = round.score(game.points)
                Text((0..3).joinToString("   ") { "${game.name(it)} ${signed(score[it])}" })
            }
            Button({ onRound(round) }, Modifier.fillMaxWidth(), enabled = complete) { Text(t("Save round", "Ronde bewaren", "Enregistrer la manche")) }
        }
    }
}

@Composable
private fun Stepper(value: Int, range: IntRange, label: String, onValue: (Int) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    IconButton({ onValue(value - 1) }, enabled = value > range.first) { Icon(Icons.Rounded.Remove, "− $label") }
    Text("$value", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium)
    IconButton({ onValue(value + 1) }, enabled = value < range.last) { Icon(Icons.Rounded.Add, "+ $label") }
}

@Composable
private fun Points(game: WiezenGame, onGame: (WiezenGame) -> Unit, onBack: () -> Unit) = Column(Modifier.fillMaxSize()) {
    ReaderBar(t("Names and points", "Namen en punten", "Noms et points"), null, onBack)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items((0..3).toList()) { player ->
            OutlinedTextField(
                game.names[player], { text -> onGame(game.copy(names = game.names.mapIndexed { i, name -> if (i == player) text.take(12) else name })) },
                Modifier.fillMaxWidth(), singleLine = true, label = { Text(t("Player ${player + 1}", "Speler ${player + 1}", "Joueur ${player + 1}")) }, shape = MaterialTheme.shapes.medium,
            )
        }
        item { SectionTitle(game.kind.label) }
        item { EmptyNote(t("What each opponent pays. Changing these also changes the rounds you already played.", "Wat elke tegenstander betaalt. Als je dit aanpast, veranderen ook de rondes die je al speelde.", "Ce que paie chaque adversaire. Un changement modifie aussi les manches déjà jouées.")) }
        items(WiezenRound.keys(game.kind)) { key ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val label = WiezenRound.label(key)
                Text(label, Modifier.weight(1f))
                Stepper(game.points[key] ?: WiezenRound.DEFAULTS.getValue(key), 0..200, label) { onGame(game.copy(points = game.points + (key to it))) }
            }
        }
        if (WiezenRound.keys(game.kind).any { it in game.points }) item {
            OutlinedButton({ onGame(game.copy(points = game.points - WiezenRound.keys(game.kind).toSet())) }) { Text(t("Back to the usual points", "Terug naar de gewone punten", "Revenir aux valeurs habituelles")) }
        }
    }
}
