package be.industriaapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.industriaapp.data.AppUpdate
import be.industriaapp.AppState
import be.industriaapp.data.Albums
import be.industriaapp.data.Alma
import be.industriaapp.data.Dish
import be.industriaapp.data.HomeSection
import be.industriaapp.data.IndustriaEvent
import be.industriaapp.data.IndustriaPage
import be.industriaapp.data.Libraries
import be.industriaapp.data.Library
import be.industriaapp.data.Magazine
import be.industriaapp.data.Recup
import be.industriaapp.t
import coil.compose.AsyncImage
import java.time.LocalDate
import kotlinx.coroutines.CancellationException

val screenPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: AppState, actions: UiActions, onEvent: (Int) -> Unit, onTab: (Tab) -> Unit, onAlma: () -> Unit, onPersonal: (Long) -> Unit, onSettings: () -> Unit, onSearch: () -> Unit, onExams: () -> Unit,
    list: LazyListState, onIndustria: (String) -> Unit, pages: suspend (String) -> IndustriaPage, recup: suspend (LocalDate) -> Recup,
) {
    val upcoming = state.upcoming.take(5)
    val today = state.dayItems(state.today)
    PullToRefreshBox(state.refreshing, actions.refresh, Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(), list,
            contentPadding = screenPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                val buttons = @Composable {
                    IconButton(actions.toggleDarkMode) {
                        Icon(
                            if (state.darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            if (state.darkMode) t("Switch to light mode", "Lichte modus", "Passer en mode clair") else t("Switch to dark mode", "Donkere modus", "Passer en mode sombre"),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onSettings) { Icon(Icons.Rounded.Settings, t("Settings", "Instellingen", "Réglages"), tint = MaterialTheme.colorScheme.primary) }
                    IconButton({ onTab(Tab.INDUSTRIA) }) {
                        Icon(Icons.Rounded.AccountCircle, t("Your Industria account", "Je Industria-account", "Ton compte Industria"), Modifier.size(32.dp), MaterialTheme.colorScheme.primary)
                    }
                }
                val screen = LocalConfiguration.current
                // Next to the buttons there is no room for the title on a small screen or with large text.
                if (screen.screenWidthDp / screen.fontScale < 340) {
                    Column {
                        Row(Modifier.fillMaxWidth(), Arrangement.End) { buttons() }
                        ScreenTitle("Industria", state.today.long(), logo = true)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { ScreenTitle("Industria", state.today.long(), logo = true) }
                        buttons()
                    }
                }
            }
            item {
                Card(onSearch, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(t("Search the app", "Zoeken in de app", "Chercher dans l'appli"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            state.update?.takeIf { it.build > state.settings.skippedUpdate }?.let { update ->
                item { UpdateCard(update, { actions.openLink(AppUpdate.DOWNLOAD) }) { actions.changeSettings(state.settings.copy(skippedUpdate = update.build)) } }
            }
            state.settings.home.filter { it !in state.settings.hidden }.forEach { section ->
                when (section) {
                    HomeSection.ACTIVITIES -> {
                    item {
                        if (upcoming.isEmpty()) {
                            EmptyNote(t("No upcoming activities on the website right now.", "Er staan nu geen komende activiteiten op de website.", "Aucune activité à venir sur le site pour le moment."))
                        } else {
                            val pager = rememberPagerState { upcoming.size }
                            HorizontalPager(pager, pageSpacing = 12.dp, contentPadding = PaddingValues(end = if (upcoming.size > 1) 28.dp else 0.dp)) {
                                HeroCard(upcoming[it], state, onEvent)
                            }
                        }
                    }
                    }
                    HomeSection.SHORTCUTS -> {
                    item {
                        // Two rows when the student uses large text, so the labels still fit.
                        val perRow = if (LocalDensity.current.fontScale > 1.3f) 2 else 4
                        FlowRow(
                            Modifier.padding(top = 6.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp),
                            maxItemsInEachRow = perRow,
                        ) {
                            Shortcut("Toledo", Icons.Rounded.School, Modifier.weight(1f)) { onTab(Tab.TOLEDO) }
                            Shortcut("Mail", Icons.Rounded.Mail, Modifier.weight(1f)) { actions.open(Links.MAIL) }
                            Shortcut(t("Books", "Boeken", "Livres"), Icons.Rounded.AutoStories, Modifier.weight(1f)) { actions.open(Links.BOOKS) }
                            Shortcut("Alma", Icons.Rounded.Restaurant, Modifier.weight(1f), onAlma)
                        }
                    }
                    item {
                        TextButton({ actions.open(Links.AUTHENTICATOR) }) {
                            Icon(Icons.Rounded.Key, contentDescription = null, Modifier.padding(end = 6.dp).size(18.dp))
                            Text("KU Leuven Authenticator")
                        }
                    }
                    }
                    HomeSection.EXAMS -> if (state.exams.isNotEmpty()) item { NextExam(state, onExams) }
                    HomeSection.TODAY -> {
                    item {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Box(Modifier.weight(1f)) { SectionTitle(t("Today", "Vandaag", "Aujourd'hui")) }
                            TextButton({ onTab(Tab.AGENDA) }) { Text(t("Full agenda", "Volledige agenda", "Agenda complet")) }
                        }
                    }
                    if (today.isEmpty()) {
                        item { EmptyNote(if (state.hasTimetable) t("Nothing planned today.", "Vandaag niets gepland.", "Rien de prévu aujourd'hui.") else t("No Industria activities today.", "Vandaag geen activiteiten van Industria.", "Pas d'activité d'Industria aujourd'hui.")) }
                    }
                    items(today) { DayItemRow(it, state.today, onEvent, onPersonal, onShift = { actions.open(Links.MY_SHIFTS) }, onRoom = actions.open) }
                    if (!state.hasTimetable) {
                        item {
                            Card(
                                onClick = { onTab(Tab.TOLEDO) },
                                colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer),
                            ) {
                                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                    Text(t("Add your class timetable", "Voeg je lessenrooster toe", "Ajoute ton horaire de cours"), style = MaterialTheme.typography.titleMedium)
                                    Text(t("See classes and activities together, and which ones overlap.", "Zie lessen en activiteiten samen, en welke overlappen.", "Vois les cours et les activités ensemble, et lesquels se chevauchent."))
                                }
                            }
                        }
                    }
                    }
                    HomeSection.MAGAZINE -> item { MagazineCard(pages) { onIndustria(MAGAZINE) } }
                    HomeSection.RECUP -> item { RecupCard(state, recup) { onIndustria(RECUP) } }
                    HomeSection.ALMA -> if (state.settings.favouriteDishes.isNotEmpty()) item { FavouriteDishes(state, onAlma) }
                    HomeSection.LIBRARY -> state.settings.favouriteLibrary?.let { id -> item { FavouriteLibrary(id, state, actions) } }
                    HomeSection.PHOTOS -> item { Photos(pages, onIndustria) }
                }
            }
        }
    }
}

@Composable
private fun HeroCard(event: IndustriaEvent, state: AppState, onEvent: (Int) -> Unit) {
    Card(onClick = { onEvent(event.id) }, shape = MaterialTheme.shapes.large) {
        Box(Modifier.fillMaxWidth().heightIn(min = 230.dp)) {
            EventImage(event, Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(banner.copy(alpha = 0.25f), banner.copy(alpha = 0.95f)))))
            Pill(event.countdown(state.now), LogoRed, Color.White, modifier = Modifier.padding(16.dp))
            Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 64.dp), Arrangement.spacedBy(4.dp)) {
                Text(event.title, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(event.dateText(), event.location).joinToString("\n"),
                    color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                ClashPill(event, state)
            }
        }
    }
}

@Composable
private fun Shortcut(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick, modifier, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 4.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** What [load] gives, or null while it loads and when there is no connection. */
@Composable
private fun <T> loadedOrNull(key: Any, load: suspend () -> T?): T? = produceState<T?>(null, key) {
    value = try {
        load()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}.value

/** The newest photo albums, side by side. */
@Composable
private fun Photos(pages: suspend (String) -> IndustriaPage, onOpen: (String) -> Unit) {
    val slug = t("media-en", "media")
    val albums = loadedOrNull(slug) { Albums.on(pages(slug)) }.orEmpty()
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Box(Modifier.weight(1f)) { SectionTitle(t("Photos", "Foto's", "Photos")) }
            TextButton({ onOpen(slug) }) { Text(t("All albums", "Alle albums", "Tous les albums")) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
            albums.forEach { album ->
                Column(Modifier.width(220.dp).clip(MaterialTheme.shapes.medium).clickable { onOpen(ALBUM + album.url) }) {
                    AsyncImage(
                        album.picture, contentDescription = null,
                        Modifier.fillMaxWidth().aspectRatio(1.5f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentScale = ContentScale.Crop,
                    )
                    Text(album.title, Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    album.text?.let { Text(it, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

/** The newest T-magazine. */
@Composable
private fun MagazineCard(pages: suspend (String) -> IndustriaPage, onClick: () -> Unit) {
    val slug = t("t-magazine-en", "t-magazine")
    val newest = loadedOrNull(slug) { Magazine.issues(pages(slug)).firstOrNull() }
    Card(onClick, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Box(Modifier.size(72.dp, 102.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                AsyncImage(newest?.cover, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text("T-magazine", style = MaterialTheme.typography.titleLarge)
                Text(
                    newest?.let { t("Newest issue", "Nieuwste editie", "Dernier numéro") + ": " + it.title }
                        ?: t("Read all the issues", "Lees alle edities", "Lis tous les numéros"),
                )
            }
        }
    }
}

/** Tonight's or the next party, in the look of Recup's site. */
@Composable
private fun RecupCard(state: AppState, load: suspend (LocalDate) -> Recup, onClick: () -> Unit) {
    // A night at the bar runs until 5 in the morning.
    val tonight = state.now.minusHours(5).toLocalDate()
    val party = loadedOrNull(tonight) { load(tonight).days.find { it.party != null && it.date >= tonight } }
    Card(onClick, colors = CardDefaults.cardColors(Color.Black, Color.White)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 126.dp)) {
            RecupCrowd(Modifier.matchParentSize())
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp), Arrangement.spacedBy(4.dp)) {
                Text("Recup", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineMedium)
                Text(
                    party?.let {
                        val day = if (it.date == tonight) t("Tonight", "Vanavond", "Ce soir") else it.date.relative(state.today)
                        "$day: ${it.party}"
                    } ?: t("Free shifts, prices and parties", "Vrije shiften, prijzen en feestjes", "Shifts libres, prix et soirées"),
                    color = RecupYellow, style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

/** Favourite dishes on the next menu of the student's restaurant. */
@Composable
private fun FavouriteDishes(state: AppState, onAlma: () -> Unit) {
    val restaurant = state.settings.almaRestaurant
    val next = loadedOrNull(restaurant to state.today) { Alma.nextMenu(restaurant, state.today) }
    val (day, menu) = next ?: return
    val name = Alma.restaurants.first { it.first == restaurant }.second
    val dishes = menu.filter(state.settings::isFavourite)
    Card(onAlma, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("$name, ${day.relative(state.today)}", style = MaterialTheme.typography.titleMedium)
            if (dishes.isEmpty()) Text(t("None of your favourite dishes is on the menu.", "Geen van je favoriete gerechten staat op het menu.", "Aucun de tes plats favoris n'est au menu."))
            dishes.forEach { Text("♥ ${it.name}") }
        }
    }
}

/** Loads again on each visit to Home, because the count changes all the time. */
@Composable
private fun FavouriteLibrary(id: String, state: AppState, actions: UiActions) {
    val library by produceState<Library?>(null, id, state.now) {
        value = try {
            Libraries.load(state.today).find { it.id == id }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    library?.let { LibraryCard(it, state.now, actions) }
}

@Composable
private fun UpdateCard(update: AppUpdate, onDownload: () -> Unit, onSkip: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(colors = CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text(t("Version ${update.version} is out", "Versie ${update.version} is er", "La version ${update.version} est là"), style = MaterialTheme.typography.titleMedium)
            Text(
                t(
                    "Download it and open the file to install it over this one. You keep everything in the app. This version keeps working too.",
                    "Download ze en open het bestand om ze over deze te installeren. Je houdt alles in de app. Deze versie blijft ook werken.",
                    "Télécharge-la et ouvre le fichier pour l'installer par-dessus. Tu gardes tout dans l'appli. Cette version continue aussi de fonctionner.",
                ),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onDownload) { Text(t("Download", "Downloaden", "Télécharger")) }
                TextButton(onSkip) { Text(t("Not now", "Niet nu", "Pas maintenant")) }
            }
        }
    }
}
