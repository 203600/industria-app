package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.industriaapp.data.Note
import be.industriaapp.data.Notes
import be.industriaapp.t

/** What the lists of notes can do. */
class NoteActions(
    val all: suspend () -> List<Note>, val open: (Note) -> Unit, val new: (course: String?) -> Unit,
    val import: (course: String?) -> Unit,
    val courses: () -> List<String>, val move: (Note, course: String?) -> Unit,
    val rename: (Note, String) -> Unit, val delete: (Note) -> Unit,
    /** Makes a zip of the notes of a course, or of all of them, and shares or saves it. */
    val export: (course: String?, share: Boolean) -> Unit = { _, _ -> },
)

val NOTES_NAME get() = t("My notes", "Mijn notities", "Mes notes de cours")

@Composable
fun NotesScreen(actions: NoteActions, course: String? = null, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        ReaderBar(course ?: NOTES_NAME, null, onBack)
        NoteList(actions, course)
    }
}

/** All notes, or those of one [course]. */
@Composable
fun NoteList(actions: NoteActions, course: String?) {
    val changes by Notes.changes.collectAsState()
    val notes by produceState<List<Note>?>(null, changes, course) { value = actions.all().filter { course == null || it.course == course } }
    LazyVerticalGrid(GridCells.Adaptive(320.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            var importing by rememberSaveable { mutableStateOf(false) }
            if (importing) ImportDialog({ importing = false }) { importing = false; actions.import(course) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Button({ actions.new(course) }) { Icon(Icons.Rounded.Add, null, Modifier.padding(end = 8.dp)); Text(t("New note", "Nieuwe notitie", "Nouvelle note")) }
                OutlinedButton({ importing = true }) { Text(t("Import", "Importeren", "Importer")) }
                if (!notes.isNullOrEmpty()) Box {
                    var exporting by remember { mutableStateOf(false) }
                    OutlinedButton({ exporting = true }) { Text(t("Export as zip", "Exporteren als zip", "Exporter en zip")) }
                    DropdownMenu(exporting, { exporting = false }) {
                        DropdownMenuItem({ Text(t("Save", "Opslaan", "Enregistrer")) }, { exporting = false; actions.export(course, false) })
                        DropdownMenuItem({ Text(t("Share", "Delen", "Partager")) }, { exporting = false; actions.export(course, true) })
                    }
                }
            }
        }
        val all = notes ?: return@LazyVerticalGrid
        if (all.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { EmptyNote(t("No notes yet. A PDF from a course shows up here once you write on it.", "Nog geen notities. Een pdf van een vak komt hier te staan zodra je erop schrijft.", "Pas encore de notes. Un PDF d'un cours apparaît ici dès que tu écris dessus.")) }
        items(all, key = { it.id }) { NoteCard(it, course == null, actions) }
    }
}

@Composable
private fun ImportDialog(onDismiss: () -> Unit, onChoose: () -> Unit) = AlertDialog(
    onDismiss, title = { Text(t("Import from Samsung Notes", "Importeren uit Samsung Notes", "Importer depuis Samsung Notes")) },
    text = {
        Text(t(
            "1. Open the note in Samsung Notes and tap Share.\n2. Choose PDF file, and then Industria.\n\nOr save the note there as a PDF file, and choose it here. You can choose more than one.\n\nYou can write on the pages here, but you can't erase what you wrote in Samsung Notes.",
            "1. Open de notitie in Samsung Notes en tik op Delen.\n2. Kies Pdf-bestand en dan Industria.\n\nOf bewaar de notitie daar als pdf-bestand en kies het hier. Je kunt er meer dan een kiezen.\n\nJe kunt hier op de pagina's schrijven, maar wat je in Samsung Notes schreef, kun je hier niet uitgommen.",
            "1. Ouvre la note dans Samsung Notes et touche Partager.\n2. Choisis Fichier PDF, puis Industria.\n\nOu enregistre la note là-bas en PDF et choisis-la ici. Tu peux en choisir plusieurs.\n\nTu peux écrire sur les pages ici, mais pas effacer ce que tu as écrit dans Samsung Notes.",
        ))
    },
    confirmButton = { TextButton(onChoose) { Text(t("Choose PDF files", "Pdf's kiezen", "Choisir des PDF")) } },
    dismissButton = { TextButton(onDismiss) { Text(t("Cancel", "Annuleren", "Annuler")) } },
)

@Composable
private fun NoteCard(note: Note, withCourse: Boolean, actions: NoteActions) {
    var renaming by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Card({ actions.open(note) }, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Icon(Icons.Rounded.Draw, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(note.course.takeIf { withCourse }, note.changed.day()).joinToString(", "), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Box {
                var open by remember { mutableStateOf(false) }
                IconButton({ open = true }) { Icon(Icons.Rounded.MoreVert, t("More", "Meer", "Plus")) }
                DropdownMenu(open, { open = false }) {
                    DropdownMenuItem({ Text(t("Rename", "Naam wijzigen", "Renommer")) }, { open = false; renaming = true })
                    if (actions.courses().isNotEmpty()) DropdownMenuItem({ Text(t("Move to a course", "Naar een vak verplaatsen", "Déplacer vers un cours")) }, { open = false; moving = true })
                    DropdownMenuItem({ Text(t("Delete", "Verwijderen", "Supprimer"), color = MaterialTheme.colorScheme.error) }, { open = false; deleting = true })
                }
            }
        }
    }
    if (renaming) TextDialog(note.title, t("Name of this note", "Naam van deze notitie", "Nom de cette note"), 1, { renaming = false }) {
        renaming = false
        if (it.isNotBlank()) actions.rename(note, it.trim())
    }
    if (moving) AlertDialog(
        { moving = false }, title = { Text(t("Move to a course", "Naar een vak verplaatsen", "Déplacer vers un cours")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (course in actions.courses() + null) if (course != note.course) TextButton({ moving = false; actions.move(note, course) }, Modifier.fillMaxWidth()) {
                    Text(course ?: t("No course", "Geen vak", "Aucun cours"), Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = { TextButton({ moving = false }) { Text(t("Cancel", "Annuleren", "Annuler")) } },
    )
    if (deleting) AlertDialog(
        { deleting = false }, title = { Text(t("Delete this note?", "Deze notitie verwijderen?", "Supprimer cette note ?")) },
        text = { Text(t("Everything you wrote on \"${note.title}\" goes. You can't undo it. The file on Toledo stays.", "Alles wat je op \"${note.title}\" schreef, is dan weg. Je kunt het niet ongedaan maken. Het bestand op Toledo blijft.", "Tout ce que tu as écrit sur « ${note.title} » disparaît. C'est irréversible. Le fichier sur Toledo reste.")) },
        confirmButton = { TextButton({ deleting = false; actions.delete(note) }) { Text(t("Delete", "Verwijderen", "Supprimer"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ deleting = false }) { Text(t("Cancel", "Annuleren", "Annuler")) } },
    )
}
