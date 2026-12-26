package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.industriaapp.data.RecupList
import be.industriaapp.data.RecupPriceGroup
import be.industriaapp.t

/** Recup's price list. Shown inside [RecupScreen], which gives it Recup's colours. */
@Composable
internal fun RecupPricesScreen(actions: UiActions, onBack: () -> Unit, load: suspend () -> List<RecupPriceGroup>) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug", "Retour")) }
            RecupHeading(t("Price list", "Prijslijst", "Liste des prix"), Modifier.padding(start = 4.dp))
        }
        Loaded(load = load) { groups ->
            var chosen by rememberSaveable { mutableStateOf<String?>(null) }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp)) {
                FilterChip(chosen == null, { chosen = null }, { Text(t("All", "Alles", "Tout")) }, shape = recupCard)
                groups.forEach { FilterChip(chosen == it.title, { chosen = it.title }, { Text(it.title) }, shape = recupCard) }
            }
            LazyColumn(contentPadding = PaddingValues(20.dp, 4.dp, 20.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(groups.filter { chosen == null || it.title == chosen }, key = { it.title }) { PriceGroup(it) }
                item {
                    EmptyNote(t("From Recup's own site. The prices at the bar count.", "Van de site van Recup. De prijzen aan de toog tellen.", "D'après le site de Recup. Les prix au bar font foi."))
                    TextButton({ actions.open(RecupList.PRICES) }) { Text(t("Open on Recup's site", "Openen op de site van Recup", "Ouvrir sur le site de Recup")) }
                }
            }
        }
    }
}

@Composable
private fun PriceGroup(group: RecupPriceGroup) = Column {
    RecupHeading(group.title, Modifier.padding(top = 10.dp, bottom = 8.dp))
    Column(Modifier.fillMaxWidth().clip(recupCard).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = 16.dp, vertical = 8.dp)) {
        group.lines.forEach { line ->
            if (line.price == null) {
                Text(line.name, Modifier.padding(top = 12.dp, bottom = 2.dp).semantics { heading() }, color = RecupYellow, style = MaterialTheme.typography.labelLarge)
            } else {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(16.dp)) {
                    Text(line.name, Modifier.weight(1f))
                    Text(line.price, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
