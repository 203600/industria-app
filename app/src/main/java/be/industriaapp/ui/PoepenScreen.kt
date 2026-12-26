package be.industriaapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import be.industriaapp.data.PoepenGame
import be.industriaapp.t

private fun signed(points: Int) = if (points > 0) "+$points" else "$points".replace('-', '−')

@Composable
fun PoepenScreen(game: PoepenGame, onGame: (PoepenGame) -> Unit, onBack: () -> Unit) = Column(Modifier.fillMaxSize()) {
    ReaderBar(t("Oh Hell", "Boerenbridge", "L'ascenseur"), null, onBack)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp)) {
        if (!game.started) Setup(game, onGame) else Play(game, onGame)
    }
}

@Composable
private fun Setup(game: PoepenGame, onGame: (PoepenGame) -> Unit) {
    Text(t(
        "Everyone says how many tricks they will win. Only an exact guess pays. The card that is turned up decides the trumps.",
        "Iedereen zegt hoeveel slagen die gaat halen. Alleen wie het precies juist heeft, krijgt punten. De omgedraaide kaart bepaalt de troef.",
        "Chacun annonce combien de plis il va faire. Seule une annonce exacte rapporte des points. La carte retournée donne l'atout.",
    ))
    Setting(t("Players", "Spelers", "Joueurs"), game.players, 3..8) { onGame(game.resized(it)) }
    Setting(t("Most cards per player", "Meeste kaarten per speler", "Maximum de cartes par joueur"), game.most, 2..PoepenGame.mostFor(game.players)) { onGame(game.copy(most = it)) }
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf(false, true).forEachIndexed { i, down ->
            val first = game.copy(down = down, rounds = emptyList()).cards
            SegmentedButton(game.down == down, { onGame(game.copy(down = down)) }, SegmentedButtonDefaults.itemShape(i, 2)) { Text("${first.first()}, ${first[1]} … ${first.last()}") }
        }
    }
    Text(t("${game.cards.size} rounds", "${game.cards.size} rondes", "${game.cards.size} manches"), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button({ onGame(game.copy(started = true)) }, Modifier.fillMaxWidth()) { Text(t("Start", "Starten", "Commencer")) }
    game.names.forEachIndexed { i, name ->
        OutlinedTextField(
            name, { text -> onGame(game.copy(names = game.names.mapIndexed { j, old -> if (j == i) text.take(12) else old })) }, Modifier.fillMaxWidth(),
            singleLine = true, label = { Text(t("Player ${i + 1}", "Speler ${i + 1}", "Joueur ${i + 1}")) }, shape = MaterialTheme.shapes.medium,
        )
    }
    SectionTitle(t("Points", "Punten", "Points"))
    Setting(t("Exact guess", "Juist voorspeld", "Annonce exacte"), game.exact, 0..50) { onGame(game.copy(exact = it)) }
    Setting(t("Extra per trick won", "Extra per gehaalde slag", "En plus par pli gagné"), game.perTrick, 0..20) { onGame(game.copy(perTrick = it)) }
    Setting(t("Lost per trick off", "Verlies per slag ernaast", "Perdu par pli d'écart"), game.perMiss, 0..20) { onGame(game.copy(perMiss = it)) }
}

@Composable
private fun Setting(label: String, value: Int, range: IntRange, onValue: (Int) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f))
    Stepper(value, range, label, onValue)
}

@Composable
private fun Play(game: PoepenGame, onGame: (PoepenGame) -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(t("Start a new game?", "Nieuw spel beginnen?", "Commencer une nouvelle partie ?")) },
        text = { Text(t("This clears all rounds. The names and points stay.", "Alle rondes worden gewist. De namen en puntentelling blijven.", "Toutes les manches sont effacées. Les noms et les valeurs restent.")) },
        confirmButton = { TextButton({ asking = false; onGame(game.copy(started = false, rounds = emptyList(), bids = null)) }) { Text(t("Clear rounds", "Rondes wissen", "Effacer")) } },
        dismissButton = { TextButton({ asking = false }) { Text(t("Cancel", "Annuleren", "Annuler")) } },
    )
    if (!game.finished) Round(game, onGame)
    Card(colors = CardDefaults.cardColors(banner, Color.White)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(6.dp)) {
            val totals = game.totals
            val best = totals.max()
            if (game.finished) {
                val winners = totals.indices.filter { totals[it] == best }.joinToString { game.name(it) }
                Text(t("Won by $winners", "Gewonnen door $winners", "Gagné par $winners"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            totals.indices.sortedByDescending { totals[it] }.forEach { player ->
                Row {
                    Text(game.name(player), Modifier.weight(1f))
                    Text("${totals[player]}".replace('-', '−'), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ onGame(game.undo()) }) { Text(t("Step back", "Stap terug", "Étape précédente")) }
        OutlinedButton({ asking = true }) { Text(t("New game", "Nieuw spel", "Nouvelle partie")) }
    }
    if (game.rounds.isNotEmpty()) SectionTitle(t("Rounds", "Rondes", "Manches"))
    game.rounds.indices.reversed().forEach { index ->
        val round = game.rounds[index]
        val score = game.score(round)
        Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.padding(12.dp)) {
                Text(t("Round ${index + 1}, cards: ${game.cards[index]}", "Ronde ${index + 1}, kaarten: ${game.cards[index]}", "Manche ${index + 1}, cartes : ${game.cards[index]}"), style = MaterialTheme.typography.labelLarge)
                game.names.indices.forEach { player ->
                    Row {
                        Text(game.name(player), Modifier.weight(1f))
                        Text(t("${round.won[player]} of ${round.bids[player]}", "${round.won[player]} van ${round.bids[player]}", "${round.won[player]} sur ${round.bids[player]}"), Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text(signed(score[player]), Modifier.weight(1f), if (score[player] < 0) LogoRed else Color.Unspecified, textAlign = TextAlign.End, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun Round(game: PoepenGame, onGame: (PoepenGame) -> Unit) {
    val bidding = game.bids == null
    // Each step starts again: from nothing for the bids, and from the bids for the tricks.
    var values by rememberSaveable(game.rounds.size, bidding) { mutableStateOf(game.bids ?: List(game.players) { 0 }) }
    val hand = game.hand
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
        Text(
            t("Round ${game.rounds.size + 1} of ${game.cards.size}", "Ronde ${game.rounds.size + 1} van ${game.cards.size}", "Manche ${game.rounds.size + 1} sur ${game.cards.size}"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            if (hand == 1) t("1 card each", "Elk 1 kaart", "1 carte chacun") else t("$hand cards each", "Elk $hand kaarten", "$hand cartes chacun"),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
        )
        Text(if (bidding) t("How many tricks does everyone bid?", "Hoeveel slagen zegt iedereen?", "Combien de plis chacun annonce-t-il ?") else t("How many tricks did everyone win?", "Hoeveel slagen haalde iedereen?", "Combien de plis chacun a-t-il gagnés ?"))
        game.order.forEach { player ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(game.name(player))
                    val note = listOfNotNull(
                        t("Dealer", "Deler", "Donneur").takeIf { player == game.dealer },
                        game.bids?.let { t("Bid ${it[player]}", "Zei ${it[player]}", "Annonce ${it[player]}") },
                    ).joinToString(", ")
                    if (note.isNotEmpty()) Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Stepper(values[player], 0..hand, game.name(player)) { values = values.mapIndexed { i, old -> if (i == player) it else old } }
            }
        }
        val sum = values.sum()
        val ready = if (bidding) game.allowed(values) else sum == hand
        Text(
            when {
                bidding && ready -> t("Bid together: $sum of $hand", "Samen gezegd: $sum van $hand", "Annoncé ensemble : $sum sur $hand")
                bidding -> t("Together that is exactly $hand. ${game.name(game.dealer)} deals and has to bid something else.", "Samen is dat precies $hand. ${game.name(game.dealer)} deelt en moet iets anders zeggen.", "Ensemble, ça fait exactement $hand. ${game.name(game.dealer)} donne et doit annoncer autre chose.")
                else -> t("Won together: $sum of $hand", "Samen gehaald: $sum van $hand", "Gagné ensemble : $sum sur $hand")
            },
            color = if (ready) MaterialTheme.colorScheme.onSurfaceVariant else LogoRed,
        )
        Button({ onGame(if (bidding) game.copy(bids = values) else game.finish(values)) }, Modifier.fillMaxWidth(), enabled = ready) {
            Text(if (bidding) t("Play this round", "Deze ronde spelen", "Jouer cette manche") else t("Save round", "Ronde bewaren", "Enregistrer la manche"))
        }
    }
}
