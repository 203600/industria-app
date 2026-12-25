package be.industriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.data.Recup
import be.industriaapp.data.RecupContact
import be.industriaapp.data.RecupDay
import be.industriaapp.data.RecupList
import be.industriaapp.data.RecupRole
import be.industriaapp.data.RecupShift
import be.industriaapp.t

@Composable
fun RecupScreen(state: AppState, actions: UiActions, onAbout: () -> Unit, onBack: () -> Unit, load: suspend () -> Recup) {
    BackHandler(onBack = onBack)
    // A night at the bar runs until 5 in the morning.
    val tonight = state.now.minusHours(5).toLocalDate()
    var role by rememberSaveable { mutableStateOf<RecupRole?>(null) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Back", "Terug")) }
            Text("Recup", style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Buttons {
                OutlinedButton({ actions.open(RecupList.PRICES) }) { Text(t("Prices", "Prijzen")) }
                OutlinedButton({ actions.open(RecupList.INSTAGRAM) }) { Text("Instagram") }
                OutlinedButton(onAbout) { Text(t("About Recup", "Over Recup")) }
            }
        }
        Loaded(tonight, load = load) { recup ->
            val roles = recup.days.flatMap { day -> day.free.map { it.role } }.distinct().sorted()
            val days = recup.days.map { day -> day.copy(free = day.free.filter { role == null || it.role == role }) }.filter { it.free.isNotEmpty() }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                recup.days.find { it.date == tonight }?.party?.let { item { TonightCard(it) } }
                val parties = recup.days.filter { it.party != null && it.date > tonight }.take(4)
                if (parties.isNotEmpty()) item {
                    SectionTitle(t("Coming up", "Binnenkort"))
                    parties.forEach { Text("${it.date.relative(state.today)}: ${it.party}", Modifier.padding(top = 6.dp)) }
                }
                item { SectionTitle(t("Free shifts", "Vrije shiften")) }
                item {
                    Text(
                        t(
                            "Tap a shift to ask ${recup.contact.name} for it. The app copies a message, which you paste in Messenger.",
                            "Tik op een shift om die aan ${recup.contact.name} te vragen. De app kopieert een bericht, dat je in Messenger plakt.",
                        ),
                    )
                }
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                        FilterChip(role == null, { role = null }, { Text(t("All", "Alles")) })
                        roles.forEach { FilterChip(role == it, { role = it }, { Text(it.label) }) }
                    }
                }
                if (days.isEmpty()) item { EmptyNote(t("No free shifts in the list right now.", "Er staan nu geen vrije shiften in de lijst.")) }
                items(days, key = { it.date.toString() }) { DayCard(it, recup.contact, state, actions) }
                item { EmptyNote(t("From Recup's own shift list. ${recup.contact.name} decides who gets a shift.", "Uit de shiftenlijst van Recup. ${recup.contact.name} beslist wie een shift krijgt.")) }
            }
        }
    }
}

@Composable
private fun TonightCard(party: String) {
    Card(colors = CardDefaults.cardColors(banner, Color.White)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(4.dp)) {
            Text(t("Tonight at Recup", "Vanavond in Recup"), style = MaterialTheme.typography.bodySmall)
            Text(party, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun DayCard(day: RecupDay, contact: RecupContact, state: AppState, actions: UiActions) {
    val clipboard = LocalClipboardManager.current
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            Text(day.date.relative(state.today), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
            day.party?.let { Text(it, Modifier.padding(horizontal = 16.dp), color = LogoRed, style = MaterialTheme.typography.bodySmall) }
            day.free.forEach { shift ->
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = t("Ask ${contact.name}", "Vraag ${contact.name}")) {
                        clipboard.setText(AnnotatedString(request(day, shift, contact)))
                        actions.open(contact.url)
                    }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(listOfNotNull(shift.role.label, shift.hours).joinToString(", "))
                        Text(
                            if (shift.free == 1) t("1 place free", "1 plaats vrij") else t("${shift.free} places free", "${shift.free} plaatsen vrij"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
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
    )
}
