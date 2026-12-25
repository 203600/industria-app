package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.data.Libraries
import be.industriaapp.data.Library
import be.industriaapp.data.Rooms
import be.industriaapp.t
import java.time.LocalDateTime

@Composable
fun LibrariesScreen(state: AppState, actions: UiActions, onBack: () -> Unit, load: suspend () -> List<Library> = { Libraries.load() }) {
    BackHandler(onBack = onBack)
    val favourite = state.settings.favouriteLibrary
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug", "Retour")) }
            Text(t("Libraries", "Bibliotheken", "Bibliothèques"), style = MaterialTheme.typography.titleLarge)
        }
        Loaded(load = load) { libraries ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text(t("Tap a star to show that library on Home.", "Tik op een ster om die bibliotheek op Home te tonen.", "Touche une étoile pour afficher cette bibliothèque sur Home.")) }
                items(libraries.sortedByDescending { it.id == favourite }, key = { it.id }) { library ->
                    LibraryCard(library, state.now, actions) {
                        IconButton({
                            actions.changeSettings(state.settings.copy(favouriteLibrary = library.id.takeIf { it != favourite }))
                        }) {
                            Icon(
                                if (library.id == favourite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                if (library.id == favourite) t("Remove ${library.name} from Home", "${library.name} van Home halen", "Retirer ${library.name} de Home")
                                else t("Show ${library.name} on Home", "${library.name} op Home tonen", "Afficher ${library.name} sur Home"),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                item { EmptyNote(t("Counted at the door by KU Leuven Libraries.", "Geteld aan de deur door KU Leuven Bibliotheken.", "Compté à l'entrée par les bibliothèques de KU Leuven.")) }
            }
        }
    }
}

@Composable
fun LibraryCard(library: Library, now: LocalDateTime, actions: UiActions, corner: @Composable () -> Unit = {}) {
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(library.name, style = MaterialTheme.typography.titleMedium)
                    Text(library.status(now), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                corner()
            }
            library.fill(now)?.let { fill ->
                LinearProgressIndicator(
                    { fill }, Modifier.fillMaxWidth(), color = if (fill > 0.85f) LogoRed else MaterialTheme.colorScheme.primary,
                )
                Text(t("${library.people} of ${library.seats} seats taken", "${library.people} van ${library.seats} plaatsen bezet", "${library.people} places occupées sur ${library.seats}"))
            }
            OutlinedButton({ actions.open(library.bookUrl) }) { Text(t("Book a seat", "Plaats reserveren", "Réserver une place")) }
        }
    }
}

/** Asks for a room number and opens KU Leuven's page with where it is. */
@Composable
fun RoomDialog(actions: UiActions, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Find a room at Groep T", "Zoek een lokaal in Groep T", "Trouver un local à Groep T")) },
        text = {
            RoomForm {
                onDismiss()
                actions.open(it)
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(t("Cancel", "Annuleren", "Annuler")) } },
    )
}

@Composable
fun RoomForm(open: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val page = Rooms.page(text)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            text, { text = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(t("Room number", "Lokaalnummer", "Numéro du local")) },
            placeholder = { Text("03.13.05") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { page?.let(open) }),
        )
        Button({ page?.let(open) }, Modifier.fillMaxWidth(), enabled = page != null) { Text(t("Find", "Zoeken", "Chercher")) }
        Text(
            t(
                "Opens KU Leuven's campus guide. It doesn't have every room. The building page has the floor plans.",
                "Opent de campusgids van KU Leuven. Niet elk lokaal staat erin. Op de pagina van het gebouw vind je de plattegronden.",
                "Ouvre le guide du campus de KU Leuven. Tous les locaux n'y sont pas. La page du bâtiment contient les plans des étages.",
            ),
        )
        TextButton({ open(Rooms.BUILDING) }) { Text(t("Open the building page", "Pagina van het gebouw openen", "Ouvrir la page du bâtiment")) }
    }
}
