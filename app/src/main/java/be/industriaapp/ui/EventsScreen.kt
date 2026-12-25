package be.industriaapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.data.IndustriaEvent
import be.industriaapp.data.clashes
import be.industriaapp.t
import java.time.ZoneId

private enum class Filter { ALL, SAVED, SIGNED_UP, FREE;

    val label
        get() = when (this) {
            ALL -> t("All", "Alles", "Tout")
            SAVED -> t("Saved", "Bewaard", "Enregistrées")
            SIGNED_UP -> t("Signed up", "Ingeschreven", "Inscrit")
            FREE -> t("No class then", "Dan geen les", "Sans cours")
        }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventsScreen(state: AppState, actions: UiActions, onEvent: (Int) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    val shown = state.upcoming.filter { event ->
        val matches = query.isBlank() ||
            listOfNotNull(event.title, event.location, event.description).any { it.contains(query.trim(), ignoreCase = true) }
        matches && when (filter) {
            Filter.ALL -> true
            Filter.SAVED -> event.id in state.savedIds
            Filter.SIGNED_UP -> event.id in state.signUps.orEmpty()
            Filter.FREE -> clashes(event, state.calendar).isEmpty()
        }
    }

    PullToRefreshBox(state.refreshing, actions.refresh, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                val updated = state.eventsUpdated?.atZone(ZoneId.systemDefault())?.toLocalDateTime()
                ScreenTitle(
                    "Events",
                    if (updated == null) t("From the website on 25 December. Pull down to refresh.", "Van de website op 25 december. Trek omlaag om te vernieuwen.", "Du site web, le 25 décembre. Tire vers le bas pour actualiser.")
                    else t("Updated ${updated.toLocalDate().relative(state.today).replaceFirstChar { it.lowercase() }} at ${updated.clock()}", "Bijgewerkt: ${updated.toLocalDate().relative(state.today).replaceFirstChar { it.lowercase() }} om ${updated.clock()}", "Mis à jour : ${updated.toLocalDate().relative(state.today).replaceFirstChar { it.lowercase() }} à ${updated.clock()}"),
                )
            }
            item {
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text(t("Search activities", "Zoek activiteiten", "Chercher une activité")) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Rounded.Close, t("Clear search", "Zoekopdracht wissen", "Effacer la recherche")) }
                    },
                    singleLine = true, shape = MaterialTheme.shapes.medium,
                )
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Filter.entries.filter {
                        when (it) {
                            Filter.FREE -> state.hasTimetable
                            Filter.SIGNED_UP -> state.loggedIn
                            else -> true
                        }
                    }.forEach {
                        FilterChip(filter == it, { filter = it }, { Text(it.label) })
                    }
                }
            }
            if (shown.isEmpty()) item {
                EmptyNote(
                    when {
                        query.isNotBlank() -> t("Nothing matches “$query”.", "Niets gevonden voor “$query”.", "Aucun résultat pour « $query ».")
                        filter == Filter.SAVED -> t("Save an activity with the bookmark and it shows up here.", "Bewaar een activiteit met de bladwijzer en ze verschijnt hier.", "Enregistre une activité avec le signet et elle apparaîtra ici.")
                        filter == Filter.SIGNED_UP -> t("You haven't signed up for any upcoming activity.", "Je bent niet ingeschreven voor een komende activiteit.", "Tu n'es inscrit à aucune activité à venir.")
                        filter == Filter.FREE -> t("Every upcoming activity overlaps a class.", "Elke komende activiteit overlapt met een les.", "Toutes les activités à venir chevauchent un cours.")
                        else -> t("No upcoming activities on the website right now.", "Er staan nu geen komende activiteiten op de website.", "Aucune activité à venir sur le site pour le moment.")
                    },
                )
            }
            items(shown, key = { it.id }) { EventCard(it, state, actions, onEvent) }
        }
    }
}

@Composable
fun EventCard(event: IndustriaEvent, state: AppState, actions: UiActions, onEvent: (Int) -> Unit) {
    Card(
        onClick = { onEvent(event.id) },
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            DateBlock(event.start.toLocalDate())
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), Arrangement.spacedBy(2.dp)) {
                Text(event.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(event.dateText(), event.location).joinToString("\n"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                )
                SignedUpPill(event, state, Modifier.padding(top = 4.dp))
                ClashPill(event, state, Modifier.padding(top = 4.dp))
            }
            SaveButton(event, state, actions)
        }
    }
}

@Composable
private fun SaveButton(event: IndustriaEvent, state: AppState, actions: UiActions) {
    val saved = event.id in state.savedIds
    IconButton({ actions.toggleSaved(event.id) }) {
        Icon(
            if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
            contentDescription = if (saved) t("Remove ${event.title} from saved", "${event.title} uit bewaard halen", "Retirer ${event.title} des activités enregistrées") else t("Save ${event.title}", "${event.title} bewaren", "Enregistrer ${event.title}"),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventSheet(event: IndustriaEvent, state: AppState, actions: UiActions, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            if (event.imageUrl != null) {
                EventImage(event, Modifier.fillMaxWidth().height(180.dp).clip(MaterialTheme.shapes.medium))
            }
            Row(verticalAlignment = Alignment.Top) {
                Text(event.title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                SaveButton(event, state, actions)
            }
            Text(
                listOfNotNull(event.dateText(), event.location).joinToString("\n"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SignedUpPill(event, state)
            ClashPill(event, state)
            clashes(event, state.calendar).take(4).forEach {
                Text(
                    "${it.start.toLocalDate().short()}, ${it.start.clock()} – ${it.end.clock()}: ${it.title}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (event.description.isNotBlank()) Text(event.description)
            Button({ actions.open(event.url) }, Modifier.fillMaxWidth()) { Text(t("Details and sign-up on Industria", "Details en inschrijven bij Industria", "Détails et inscription sur Industria")) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ actions.addToCalendar(event) }) { Text(t("Add to calendar", "In agenda zetten", "Ajouter au calendrier")) }
                OutlinedButton({ actions.share(event) }) { Text(t("Share", "Delen", "Partager")) }
            }
        }
    }
}
