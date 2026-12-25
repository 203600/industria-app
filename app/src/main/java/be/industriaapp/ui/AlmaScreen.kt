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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import be.industriaapp.data.Alma
import be.industriaapp.data.AlmaDay
import be.industriaapp.data.Dish
import be.industriaapp.data.Settings
import be.industriaapp.t
import coil.compose.AsyncImage
import java.time.LocalDate

@Composable
fun AlmaScreen(
    today: LocalDate, settings: Settings, onSettings: (Settings) -> Unit, onBack: () -> Unit,
    load: suspend (String, LocalDate) -> AlmaDay = Alma::day,
) {
    val restaurant = settings.almaRestaurant
    var chosen by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    // Until the student picks a day, this is the first day with a menu.
    var next by rememberSaveable(restaurant) { mutableStateOf<LocalDate?>(null) }
    val day = chosen ?: next ?: today
    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug", "Retour")) }
            Text(t("Alma menu", "Alma-menu", "Menu Alma"), style = MaterialTheme.typography.titleLarge)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp)) {
            Alma.restaurants.forEach { (id, name) -> FilterChip(restaurant == id, { onSettings(settings.copy(almaRestaurant = id)) }, { Text(name) }) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ chosen = day.minusDays(1) }, enabled = day > today) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, t("Previous day", "Vorige dag", "Jour précédent"))
            }
            Text(day.relative(today), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
            IconButton({ chosen = day.plusDays(1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, t("Next day", "Volgende dag", "Jour suivant")) }
        }
        val menu: suspend () -> List<Dish> = {
            chosen?.let { load(restaurant, it).menu } ?: Alma.nextMenu(restaurant, today, load)?.let { (first, dishes) -> next = first; dishes }.orEmpty()
        }
        Loaded(restaurant, chosen, load = menu) { menu ->
            LazyColumn(
                Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (menu.isEmpty()) item { EmptyNote(if (chosen == null) t("No menu planned yet.", "Nog geen menu gepland.", "Pas encore de menu prévu.") else t("No menu for this day. The restaurant is probably closed.", "Geen menu voor deze dag. Het restaurant is waarschijnlijk gesloten.", "Pas de menu pour ce jour. Le restaurant est probablement fermé.")) }
                if (chosen == null && day != today && menu.isNotEmpty()) item { EmptyNote(t("No menu until then, so this is the next one.", "Tot dan is er geen menu, dus dit is het volgende.", "Pas de menu d'ici là, voici donc le prochain.")) }
                menu.groupBy { it.category }.forEach { (category, dishes) ->
                    item { SectionTitle(category) }
                    items(dishes) { DishRow(it, settings.isFavourite(it)) { onSettings(settings.toggleFavourite(it)) } }
                }
                if (menu.isNotEmpty()) item { EmptyNote(t("Prices for KU Leuven students and staff. Source: alma.be", "Prijzen voor studenten en personeel van KU Leuven. Bron: alma.be", "Prix pour les étudiants et le personnel de KU Leuven. Source : alma.be")) }
            }
        }
    }
}

@Composable
private fun DishRow(dish: Dish, favourite: Boolean, onFavourite: () -> Unit) {
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            AsyncImage(
                dish.imageUrl, contentDescription = null,
                Modifier.size(64.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop,
            )
            Column(Modifier.weight(1f)) {
                Text(dish.name, style = MaterialTheme.typography.titleMedium)
                if (dish.labels.isNotEmpty()) {
                    Text(dish.labels.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            dish.prices.firstOrNull()?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
            IconButton(onFavourite) {
                Icon(
                    if (favourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (favourite) t("Remove ${dish.name} from favourites", "${dish.name} uit favorieten halen", "Retirer ${dish.name} des favoris") else t("Add ${dish.name} to favourites", "${dish.name} als favoriet bewaren", "Ajouter ${dish.name} aux favoris"),
                    tint = if (favourite) LogoRed else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
