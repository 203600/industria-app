package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.data.Recup
import be.industriaapp.data.RecupContact
import be.industriaapp.data.RecupDay
import be.industriaapp.data.RecupList
import be.industriaapp.data.RecupPriceGroup
import be.industriaapp.data.RecupPrices
import be.industriaapp.data.RecupRole
import be.industriaapp.data.RecupShift
import be.industriaapp.t
import coil.compose.AsyncImage
import java.time.LocalDate

/** The look of fakbarrecup.be: black with yellow, in light and in dark mode. */
val RecupYellow = Color(0xFFE0DE4C)
private val recupColors = darkColorScheme(
    primary = RecupYellow, onPrimary = Color.Black, secondaryContainer = RecupYellow, onSecondaryContainer = Color.Black,
    background = Color.Black, onBackground = Color.White, surface = Color.Black, onSurface = Color.White,
    onSurfaceVariant = Color(0xFFB5B5B5), surfaceContainerLow = Color(0xFF171717), outline = Color(0xFF6E6E6E),
)
private const val PHOTOS = "https://fakbarrecup.be/images/2022/07/15"
internal val recupCard = RoundedCornerShape(6.dp)

@Composable
fun RecupScreen(
    state: AppState, actions: UiActions, onAbout: () -> Unit, onBack: () -> Unit,
    prices: suspend () -> List<RecupPriceGroup> = RecupPrices::load, load: suspend () -> Recup,
) {
    BackHandler(onBack = onBack)
    // A night at the bar runs until 5 in the morning.
    val tonight = state.now.minusHours(5).toLocalDate()
    var role by rememberSaveable { mutableStateOf<RecupRole?>(null) }
    var loaded by remember(tonight) { mutableStateOf<Recup?>(null) }
    var showPrices by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    MaterialTheme(recupColors, MaterialTheme.shapes, MaterialTheme.typography) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            if (showPrices) RecupPricesScreen(actions, { showPrices = false }, prices) else LazyColumn(
                state = list, contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Header(onBack) }
                item {
                    Row(Modifier.padding(horizontal = 20.dp).height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
                        PhotoTile("drank-2.jpg", t("Price list", "Prijslijst", "Liste des prix"), t("Our prices", "Onze prijzen", "Nos prix"), Modifier.weight(1f)) { showPrices = true }
                        PhotoTile("rood-2.jpg", t("The bar", "De fakbar", "Le bar"), t("About Recup", "Over Recup", "À propos de Recup"), Modifier.weight(1f), onAbout)
                    }
                }
                item {
                    TextButton({ actions.open(RecupList.INSTAGRAM) }, Modifier.padding(horizontal = 12.dp)) { Text("Instagram @fakbar_recup") }
                }
                val recup = loaded
                if (recup == null) {
                    item { Loaded(tonight, load = load) { LaunchedEffect(it) { loaded = it } } }
                } else {
                    shifts(recup, tonight, role, { role = it }, state, actions)
                }
            }
        }
    }
}

private fun LazyListScope.shifts(
    recup: Recup, tonight: LocalDate, role: RecupRole?, onRole: (RecupRole?) -> Unit, state: AppState, actions: UiActions,
) {
    val side = Modifier.padding(horizontal = 20.dp)
    val roles = recup.days.flatMap { day -> day.free.map { it.role } }.distinct().sorted()
    val days = recup.days.map { day -> day.copy(free = day.free.filter { role == null || it.role == role }) }.filter { it.free.isNotEmpty() }
    val parties = recup.days.filter { it.party != null && it.date > tonight }.take(4)
    recup.days.find { it.date == tonight }?.party?.let { item { Column(side) { TonightCard(it) } } }
    if (parties.isNotEmpty()) item {
        Column(side) {
            RecupHeading(t("Coming up", "Binnenkort", "Bientôt"))
            parties.forEach { day ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(14.dp)) {
                    Text(day.date.short(), Modifier.widthIn(min = 92.dp), color = RecupYellow)
                    Text(day.party.orEmpty(), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    item {
        Column(side, Arrangement.spacedBy(8.dp)) {
            RecupHeading(t("Free shifts", "Vrije shiften", "Shifts libres"))
            Text(
                t(
                    "Tap a shift to ask ${recup.contact.name} for it. The app copies a message, which you paste in Messenger.",
                    "Tik op een shift om die aan ${recup.contact.name} te vragen. De app kopieert een bericht, dat je in Messenger plakt.",
                    "Touche un shift pour le demander à ${recup.contact.name}. L'appli copie un message, que tu colles dans Messenger.",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    item {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp)) {
            FilterChip(role == null, { onRole(null) }, { Text(t("All", "Alles", "Tout")) }, shape = recupCard)
            roles.forEach { FilterChip(role == it, { onRole(it) }, { Text(it.label) }, shape = recupCard) }
        }
    }
    if (days.isEmpty()) item { EmptyNote(t("No free shifts in the list right now.", "Er staan nu geen vrije shiften in de lijst.", "Aucun shift libre dans la liste pour le moment."), side) }
    items(days, key = { it.date.toString() }) { Column(side) { DayCard(it, recup.contact, state, actions) } }
    item { EmptyNote(t("From Recup's own shift list. ${recup.contact.name} decides who gets a shift.", "Uit de shiftenlijst van Recup. ${recup.contact.name} beslist wie een shift krijgt.", "D'après la liste de shifts de Recup. ${recup.contact.name} décide qui reçoit un shift."), side) }
}

/** A black and white photo of the crowd, from Recup's site. */
@Composable
fun RecupCrowd(modifier: Modifier) = AsyncImage(
    "$PHOTOS/284769126_1703371296684055_8713728246592129440_n.jpg", contentDescription = null,
    modifier, alpha = 0.55f, contentScale = ContentScale.Crop,
    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
)

/** Recup's logo over a photo of the crowd, with the slanted edge of their site. Both come from there. */
@Composable
private fun Header(onBack: () -> Unit) {
    val slanted = GenericShape { size, _ ->
        lineTo(size.width, 0f)
        lineTo(size.width, size.height)
        lineTo(0f, size.height * 0.8f)
        close()
    }
    Box(Modifier.fillMaxWidth().height(210.dp)) {
        RecupCrowd(Modifier.fillMaxSize().clip(slanted))
        // The name stays readable when the logo can't load.
        var logo by remember { mutableStateOf(false) }
        if (!logo) Text("Recup", Modifier.align(Alignment.Center), style = MaterialTheme.typography.displayMedium, fontFamily = FontFamily.Serif)
        AsyncImage(
            "$PHOTOS/cupppie.png", contentDescription = if (logo) "Recup" else null,
            Modifier.align(Alignment.Center).fillMaxWidth(0.8f).height(150.dp), contentScale = ContentScale.Fit, onSuccess = { logo = true },
        )
        IconButton(onBack, Modifier.padding(4.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug", "Retour")) }
    }
}

@Composable
internal fun RecupHeading(text: String, modifier: Modifier = Modifier.padding(top = 14.dp)) = Text(
    text, modifier.semantics { heading() }, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.headlineMedium,
)

/** A darkened photo with a yellow button that has the double edge of Recup's site. */
@Composable
private fun PhotoTile(photo: String, title: String, button: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 170.dp).clip(recupCard).background(Color(0xFF171717)).clickable(onClick = onClick), Alignment.BottomCenter) {
        AsyncImage("$PHOTOS/$photo", contentDescription = null, Modifier.matchParentSize(), alpha = 0.6f, contentScale = ContentScale.Crop)
        Column(Modifier.padding(horizontal = 8.dp, vertical = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Text(title.uppercase(), style = MaterialTheme.typography.titleMedium)
            Box(Modifier.border(1.dp, RecupYellow).padding(horizontal = 0.dp, vertical = 4.dp)) {
                Text(button, Modifier.background(RecupYellow).padding(horizontal = 14.dp, vertical = 6.dp), color = Color.Black, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun TonightCard(party: String) {
    Column(Modifier.fillMaxWidth().border(2.dp, RecupYellow).padding(6.dp).background(RecupYellow).padding(16.dp), Arrangement.spacedBy(4.dp)) {
        Text(t("Tonight at Recup", "Vanavond in Recup", "Ce soir au Recup"), color = Color.Black)
        Text(party, color = Color.Black, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DayCard(day: RecupDay, contact: RecupContact, state: AppState, actions: UiActions) {
    val clipboard = LocalClipboardManager.current
    Column(Modifier.fillMaxWidth().clip(recupCard).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(vertical = 12.dp)) {
        Text(day.date.relative(state.today), Modifier.padding(horizontal = 16.dp), fontFamily = FontFamily.Serif, style = MaterialTheme.typography.titleLarge)
        day.party?.let { Text(it, Modifier.padding(horizontal = 16.dp), color = RecupYellow, style = MaterialTheme.typography.labelLarge) }
        day.free.forEach { shift ->
            Row(
                Modifier.fillMaxWidth().clickable(onClickLabel = t("Ask ${contact.name}", "Vraag ${contact.name}", "Demander à ${contact.name}")) {
                    clipboard.setText(AnnotatedString(request(day, shift, contact)))
                    actions.open(contact.url)
                }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(listOfNotNull(shift.role.label, shift.hours).joinToString(", "))
                    Text(
                        if (shift.free == 1) t("1 place free", "1 plaats vrij", "1 place libre") else t("${shift.free} places free", "${shift.free} plaatsen vrij", "${shift.free} places libres"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                }
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = RecupYellow)
            }
        }
    }
}

private fun request(day: RecupDay, shift: RecupShift, contact: RecupContact): String {
    val role = shift.role.label.let { if (shift.role == RecupRole.DJ) it else it.lowercase() }
    val time = shift.hours?.let { " ($it)" }.orEmpty()
    return t(
        "Hi ${contact.name}! Is the $role shift at Recup on ${day.date.long()}$time still free? I'd like to do it.",
        "Hoi ${contact.name}! Is de shift als $role in Recup op ${day.date.long()}$time nog vrij? Ik wil die graag doen.",
        "Salut ${contact.name} ! Le shift ($role) au Recup le ${day.date.long()}$time est-il encore libre ? J'aimerais le faire.",
    )
}
