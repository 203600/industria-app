package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.industriaapp.data.Findable
import be.industriaapp.data.Search
import be.industriaapp.t

@Composable
fun SearchScreen(all: List<Findable>, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val found = remember(query, all) { Search.find(query, all) }
    Column(Modifier.fillMaxSize()) {
        ReaderBar(t("Search", "Zoeken", "Rechercher"), null, onBack)
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp).focusRequester(focus), singleLine = true, shape = MaterialTheme.shapes.medium,
            placeholder = { Text(t("Courses, activities, classes, rooms…", "Vakken, activiteiten, lessen, lokalen…", "Cours, activités, horaires, locaux…")) },
        )
        LazyColumn(Modifier.fillMaxSize().padding(top = 12.dp), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (query.isNotBlank() && found.isEmpty()) item { EmptyNote(t("Nothing found.", "Niets gevonden.", "Rien trouvé.")) }
            items(found) {
                Card(it.open, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(it.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (it.detail.isNotEmpty()) Text(it.detail, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
