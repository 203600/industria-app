package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.industriaapp.data.IndustriaPage
import be.industriaapp.data.PageBlock
import be.industriaapp.t
import coil.compose.AsyncImage

/** A page of industria.be, laid out as part of the app. */
@Composable
fun IndustriaPageScreen(
    slug: String,
    title: String,
    color: Color,
    member: Boolean,
    load: suspend (String) -> IndustriaPage,
    onLink: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(12.dp).fillMaxWidth().clip(MaterialTheme.shapes.large).background(color)
                .padding(start = 4.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug", "Retour"), tint = Color.White) }
            Text(
                title, Modifier.semantics { heading() }, color = Color.White,
                style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        Loaded(slug, load = { load(slug) }) { page -> PageContent(page, member, onLink) }
    }
}

@Composable
private fun PageContent(page: IndustriaPage, member: Boolean, onLink: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val questions = page.blocks.count { it is PageBlock.Foldout }
    val shown = page.blocks.filter { block ->
        when {
            query.isNotBlank() -> block is PageBlock.Foldout && block.contains(query.trim())
            // Members don't need the offer to become one.
            member && block is PageBlock.Group -> block.blocks.none { it is PageBlock.Action && it.url == Links.MEMBERSHIP }
            else -> true
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (questions > 6) item {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text(t("Search questions", "Zoek in de vragen", "Chercher dans les questions")) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true, shape = MaterialTheme.shapes.medium,
            )
        }
        if (query.isNotBlank() && shown.isEmpty()) item { EmptyNote(t("Nothing matches “$query”.", "Niets gevonden voor “$query”.", "Aucun résultat pour « $query ».")) }
        items(shown) { Block(it, onLink) }
        item { TextButton({ onLink(page.url + BROWSER) }) { Text(t("See this page on the website", "Bekijk deze pagina op de website", "Voir cette page sur le site")) } }
    }
}

private fun PageBlock.contains(text: String): Boolean = when (this) {
    is PageBlock.Heading -> this.text.contains(text, true)
    is PageBlock.Paragraph -> html.contains(text, true)
    is PageBlock.Action -> label.contains(text, true)
    is PageBlock.Picture -> false
    is PageBlock.Group -> blocks.any { it.contains(text) }
    is PageBlock.Foldout -> title.contains(text, true) || blocks.any { it.contains(text) }
}

@Composable
private fun Block(block: PageBlock, onLink: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    when (block) {
        is PageBlock.Heading -> if (block.large) SectionTitle(block.text) else Text(
            block.text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
        )
        is PageBlock.Paragraph -> HtmlText(block.html, onLink)
        is PageBlock.Action -> FilledTonalButton({ onLink(block.url) }) { Text(block.label) }
        is PageBlock.Picture -> AsyncImage(
            block.url, block.description.ifBlank { null },
            Modifier.fillMaxWidth().aspectRatio((block.ratio ?: 1.5f).coerceIn(0.7f, 3f))
                .clip(MaterialTheme.shapes.medium).background(colors.surfaceContainerHigh),
            contentScale = ContentScale.Crop,
        )
        is PageBlock.Group -> Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(colors.surfaceContainerLow)) {
            val portrait = block.blocks.firstOrNull { it is PageBlock.Picture }.takeIf { block.person } as PageBlock.Picture?
            Row(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                if (portrait != null) AsyncImage(
                    portrait.url, contentDescription = null,
                    Modifier.size(64.dp).clip(CircleShape).background(colors.surfaceContainerHigh), contentScale = ContentScale.Crop,
                )
                Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                    block.blocks.filter { it !== portrait }.forEach { Block(it, onLink) }
                }
            }
        }
        is PageBlock.Foldout -> {
            var open by rememberSaveable(block.title) { mutableStateOf(false) }
            Card({ open = !open }, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(colors.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(block.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (open) t("Collapse", "Inklappen", "Réduire") else t("Expand", "Uitklappen", "Développer"))
                    }
                    if (open) block.blocks.forEach { Block(it, onLink) }
                }
            }
        }
    }
}

/** Marks a link that has to open as a web page, although the app can show it itself. */
const val BROWSER = "#website"
