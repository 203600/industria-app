package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.industriaapp.data.Search
import be.industriaapp.data.Song
import be.industriaapp.data.kringSongs
import be.industriaapp.t

/** [open] is the title of the song on screen. An empty title is a new one. */
@Composable
fun SongsScreen(shipped: List<Song>, own: List<Song>, open: String?, onOpen: (String?) -> Unit, onOwn: (List<Song>) -> Unit, onWeb: (String) -> Unit, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var allKringen by rememberSaveable { mutableStateOf(false) }
    val songs = (shipped + own).sortedWith(compareBy({ !it.title.startsWith("Industrialied") }, { Search.plain(it.title) }))
    val song = songs.find { it.title == open }
    BackHandler { if (open == null) onBack() else onOpen(null) }
    Column(Modifier.fillMaxSize()) {
        when {
            open == "" -> NewSong(songs, { onOwn(own + it); onOpen(it.title) }) { onOpen(null) }
            song != null -> {
                ReaderBar(song.title, song.origin, { onOpen(null) })
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(20.dp)) {
                    // Large, because a cantus is dark and loud.
                    Text(song.text, fontSize = 20.sp, lineHeight = 30.sp)
                    if (song in own) TextButton({ onOwn(own - song); onOpen(null) }) { Text(t("Delete this song", "Dit lied verwijderen", "Supprimer cette chanson"), color = MaterialTheme.colorScheme.error) }
                }
            }
            else -> {
                ReaderBar(t("Songbook", "Liederboek", "Chansonnier"), null, onBack)
                val found = songs.filter { s -> Search.plain(query).let { it in Search.plain(s.title) || it in Search.plain(s.text) } }
                val kringen = if (query.isBlank()) kringSongs.takeIf { allKringen }.orEmpty() else kringSongs.filter { Search.plain(query) in Search.plain(kringTitle(it.kring)) }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        OutlinedTextField(
                            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium,
                            placeholder = { Text(t("Search a title or a line", "Zoek een titel of een regel", "Cherche un titre ou une ligne")) },
                        )
                    }
                    if (query.isBlank()) item {
                        OutlinedButton({ allKringen = !allKringen }, Modifier.fillMaxWidth()) {
                            Text(if (allKringen) t("Show fewer", "Minder tonen", "Afficher moins") else t("Songs of other student associations", "Liederen van andere Leuvense kringen", "Chansons des autres cercles de Louvain"))
                        }
                    }
                    items(kringen) {
                        Card({ onWeb(it.url) }, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(kringTitle(it.kring), style = MaterialTheme.typography.titleMedium)
                                Text(t("Opens the page with the text", "Opent de pagina met de tekst", "Ouvre la page avec le texte"))
                            }
                        }
                    }
                    // Newer songs are still under copyright, so those stay on Rondgezang's own site.
                    item { OutlinedButton({ onWeb(Links.RONDGEZANG) }, Modifier.fillMaxWidth()) { Text(t("More songs on Rondgezang", "Meer liederen op Rondgezang", "Plus de chansons sur Rondgezang")) } }
                    items(found) {
                        Card({ onOpen(it.title) }, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(it.title, style = MaterialTheme.typography.titleMedium)
                                Text(it.origin ?: t("Added by you", "Door jou toegevoegd", "Ajoutée par toi"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (found.isEmpty() && kringen.isEmpty()) item { EmptyNote(t("No song found.", "Geen lied gevonden.", "Aucune chanson trouvée.")) }
                    item { OutlinedButton({ onOpen("") }, Modifier.fillMaxWidth()) { Text(t("Add your own song", "Eigen lied toevoegen", "Ajouter ta chanson")) } }
                    item {
                        Text(
                            t("Most of these texts come from Rondgezang. They are no longer under copyright, and Industria gave permission for its own songs. Songs that you add stay on this phone.", "De meeste teksten komen van Rondgezang. Er rust geen auteursrecht meer op, en Industria gaf toestemming voor de eigen liederen. Liederen die je toevoegt, blijven op deze telefoon.", "La plupart des textes viennent de Rondgezang. Ils ne sont plus protégés par le droit d'auteur, et Industria a donné son accord pour ses propres chansons. Les chansons que tu ajoutes restent sur ce téléphone."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun kringTitle(kring: String) = t("Song of $kring", "Kringlied $kring", "Chanson de $kring")

@Composable
private fun NewSong(songs: List<Song>, onSave: (Song) -> Unit, onBack: () -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    val taken = songs.any { it.title == title.trim() }
    ReaderBar(t("Add your own song", "Eigen lied toevoegen", "Ajouter ta chanson"), null, onBack)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            title, { title = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(t("Title", "Titel", "Titre")) }, isError = taken,
            supportingText = if (taken) ({ Text(t("There is already a song with this title.", "Er is al een lied met deze titel.", "Il y a déjà une chanson avec ce titre.")) }) else null,
        )
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(t("Text", "Tekst", "Texte")) }, minLines = 8)
        Button({ onSave(Song(title.trim(), text.trim())) }, Modifier.fillMaxWidth(), enabled = title.isNotBlank() && text.isNotBlank() && !taken) { Text(t("Save", "Bewaren", "Enregistrer")) }
    }
}
