package be.industriaapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role as SemanticRole
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import be.industriaapp.data.Role
import be.industriaapp.data.Undercover
import be.industriaapp.t

/** What the players chose before the game, and the words they already had. */
data class UndercoverSetup(
    val names: List<String> = List(5) { "" },
    val undercovers: Int = 1,
    val white: Boolean = false,
    val used: Set<String> = emptySet(),
)

@Composable
fun UndercoverScreen(setup: UndercoverSetup, game: Undercover?, onSetup: (UndercoverSetup) -> Unit, onGame: (Undercover?) -> Unit, onBack: () -> Unit) {
    fun start() {
        val names = setup.names.mapIndexed { i, name -> name.trim().ifEmpty { t("Player ${i + 1}", "Speler ${i + 1}", "Joueur ${i + 1}") } }
        val next = Undercover.start(names, setup.undercovers, setup.white, used = setup.used)
        onSetup(setup.copy(used = setup.used + next.word + next.undercoverWord))
        onGame(next)
    }
    Column(Modifier.fillMaxSize()) {
        ReaderBar("Undercover", null, onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp)) {
            when {
                game == null -> Setup(setup, onSetup, ::start)
                game.showing < game.names.size -> ShowWord(game, onGame)
                game.revealed != null -> Revealed(game, onGame)
                game.civiliansWon != null -> End(game, ::start) { onGame(null) }
                else -> Vote(game, onGame) { onGame(null) }
            }
        }
    }
}

@Composable
private fun Setup(setup: UndercoverSetup, onSetup: (UndercoverSetup) -> Unit, onStart: () -> Unit) {
    Text(t(
        "Everyone secretly gets the same word, but the undercover gets one that looks like it. In turn, say one thing about your word. Then vote together on who to throw out.",
        "Iedereen krijgt stiekem hetzelfde woord, maar de undercover krijgt er een dat erop lijkt. Zeg om de beurt iets over je woord. Stem daarna samen wie eruit gaat.",
        "Tout le monde reçoit en secret le même mot, mais l'undercover en reçoit un qui y ressemble. Chacun dit une chose sur son mot. Votez ensuite pour éliminer quelqu'un.",
    ))
    fun change(names: List<String>, undercovers: Int, white: Boolean) = onSetup(setup.copy(names = names, white = white, undercovers = undercovers.coerceIn(1, Undercover.most(names.size, white))))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(t("Players", "Spelers", "Joueurs"), Modifier.weight(1f))
        Stepper(setup.names.size, (if (setup.white) 5 else 3)..12, t("players", "spelers", "joueurs")) { n -> change(List(n) { setup.names.getOrElse(it) { "" } }, setup.undercovers, setup.white) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Undercovers", Modifier.weight(1f))
        Stepper(setup.undercovers, 1..Undercover.most(setup.names.size, setup.white), "undercovers") { change(setup.names, it, setup.white) }
    }
    if (setup.names.size >= 5) Row(
        Modifier.toggleable(setup.white, role = SemanticRole.Switch) { change(setup.names, setup.undercovers, it) }, verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Mr. White")
            Text(t("Gets no word at all and has to bluff", "Krijgt geen woord en moet bluffen", "Ne reçoit aucun mot et doit bluffer"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(setup.white, null)
    }
    Button(onStart, Modifier.fillMaxWidth()) { Text(t("Start", "Starten", "Commencer")) }
    setup.names.forEachIndexed { i, name ->
        OutlinedTextField(
            name, { text -> change(setup.names.mapIndexed { j, old -> if (j == i) text.take(16) else old }, setup.undercovers, setup.white) }, Modifier.fillMaxWidth(),
            singleLine = true, label = { Text(t("Player ${i + 1}", "Speler ${i + 1}", "Joueur ${i + 1}")) }, shape = MaterialTheme.shapes.medium,
        )
    }
}

@Composable
private fun Banner(small: String, large: String, color: Color = NavyBright) = Card(colors = CardDefaults.cardColors(color, Color.White)) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 20.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Text(small, textAlign = TextAlign.Center)
        Text(large, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ShowWord(game: Undercover, onGame: (Undercover) -> Unit) {
    // Starts hidden again for each player.
    var open by remember(game.showing) { mutableStateOf(false) }
    val name = game.names[game.showing]
    if (!open) {
        Banner(t("Give the phone to", "Geef de gsm aan", "Donne le téléphone à"), name)
        Button({ open = true }, Modifier.fillMaxWidth()) { Text(t("Show my word", "Toon mijn woord", "Montrer mon mot")) }
    } else {
        val word = game.wordOf(game.showing)
        Banner(
            if (word == null) t("You have no word. Bluff!", "Je hebt geen woord. Bluf!", "Tu n'as pas de mot. Bluffe !") else t("$name, your word is", "$name, je woord is", "$name, ton mot est"),
            word ?: Role.MR_WHITE.label, LogoRed,
        )
        Button({ onGame(game.copy(showing = game.showing + 1)) }, Modifier.fillMaxWidth()) { Text(t("Hide it and pass on", "Verbergen en doorgeven", "Cacher et passer")) }
    }
}

@Composable
private fun Vote(game: Undercover, onGame: (Undercover) -> Unit, onStop: () -> Unit) {
    // Someone always starts, and Mr. White would give away too much by going first.
    val starter = remember(game.out) { game.alive.filter { game.roles[it] != Role.MR_WHITE }.random() }
    Banner(t("Say something about your word. Starts:", "Zeg iets over je woord. Begint:", "Dites une chose sur votre mot. Commence :"), game.names[starter])
    val left = game.alive.count { game.roles[it] != Role.CIVILIAN }
    Text(t("Still hidden: $left. Then vote and tap who has to leave.", "Nog verborgen: $left. Stem daarna en tik op wie eruit moet.", "Encore cachés : $left. Votez ensuite et touchez qui doit partir."))
    game.names.forEachIndexed { i, name ->
        if (i in game.out) Text("$name: ${game.roles[i].label}", Modifier.padding(horizontal = 16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        else OutlinedButton({ onGame(game.voteOut(i)) }, Modifier.fillMaxWidth()) { Text(name) }
    }
    TextButton(onStop) { Text(t("Stop this game", "Dit spel stoppen", "Arrêter cette partie")) }
}

@Composable
private fun Revealed(game: Undercover, onGame: (Undercover) -> Unit) {
    val player = game.revealed ?: return
    val role = game.roles[player]
    Banner(t("${game.names[player]} was", "${game.names[player]} was", "${game.names[player]} était"), role.label, if (role == Role.CIVILIAN) NavyBright else LogoRed)
    if (role == Role.MR_WHITE) {
        Text(t("Mr. White may guess the word of the civilians. Was it right?", "Mr. White mag het woord van de burgers raden. Was het juist?", "Mr. White peut deviner le mot des civils. C'était juste ?"))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button({ onGame(game.copy(revealed = null, whiteGuessed = true)) }, Modifier.weight(1f)) { Text(t("Yes", "Ja", "Oui")) }
            Button({ onGame(game.copy(revealed = null)) }, Modifier.weight(1f)) { Text(t("No", "Nee", "Non")) }
        }
    } else {
        Button({ onGame(game.copy(revealed = null)) }, Modifier.fillMaxWidth()) { Text(t("Go on", "Verder", "Continuer")) }
    }
}

@Composable
private fun End(game: Undercover, onAgain: () -> Unit, onSetup: () -> Unit) {
    val won = when {
        game.whiteGuessed -> "Mr. White"
        game.civiliansWon == true -> t("The civilians", "De burgers", "Les civils")
        else -> game.alive.filter { game.roles[it] != Role.CIVILIAN }.joinToString { game.names[it] }
    }
    Banner(t("Won by", "Gewonnen door", "Gagné par"), won, if (game.civiliansWon == true) NavyBright else LogoRed)
    Text(t("The words were ${game.word} and ${game.undercoverWord}.", "De woorden waren ${game.word} en ${game.undercoverWord}.", "Les mots étaient ${game.word} et ${game.undercoverWord}."), fontWeight = FontWeight.Bold)
    game.names.forEachIndexed { i, name -> Text("$name: ${game.roles[i].label}") }
    Button(onAgain, Modifier.fillMaxWidth()) { Text(t("Play again", "Nog eens", "Rejouer")) }
    OutlinedButton(onSetup, Modifier.fillMaxWidth()) { Text(t("Change the players", "Spelers aanpassen", "Changer les joueurs")) }
}
