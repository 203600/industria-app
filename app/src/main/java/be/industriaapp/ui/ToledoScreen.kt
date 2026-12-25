package be.industriaapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.TimetableImportState
import be.industriaapp.ToledoState
import be.industriaapp.data.Announcement
import be.industriaapp.data.CalendarSource
import be.industriaapp.data.Course
import be.industriaapp.data.KuLoket
import be.industriaapp.data.Toledo
import be.industriaapp.t
import java.time.Instant
import java.time.ZoneId

fun Instant.day(): String = atZone(ZoneId.systemDefault()).toLocalDate().short()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToledoScreen(state: AppState, toledo: ToledoState, actions: UiActions, onCourse: (String) -> Unit, onAlma: () -> Unit, onLibraries: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var findRoom by rememberSaveable { mutableStateOf(false) }
    if (findRoom) RoomDialog(actions) { findRoom = false }
    val deadlines = toledo.calendar.filter { it.end > state.now }.take(5)
    val courses = toledo.courses.filter { it.name.contains(query.trim(), true) || it.code.contains(query.trim(), true) }

    PullToRefreshBox(toledo.loading && toledo.signedIn, actions.refreshToledo, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { ScreenTitle("Toledo") }
            if (!toledo.signedIn) item { LoginCard(toledo, actions) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToledoTile(t("Alma menu", "Alma-menu"), Icons.Rounded.Restaurant, Modifier.weight(1f), onAlma)
                    ToledoTile("Mail", Icons.Rounded.Mail, Modifier.weight(1f)) { actions.open(Links.MAIL) }
                    ToledoTile("KU Loket", Icons.Rounded.ManageAccounts, Modifier.weight(1f)) { actions.open(Links.KU_LOKET) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToledoTile(t("Libraries", "Bibliotheken"), Icons.Rounded.LocalLibrary, Modifier.weight(1f), onLibraries)
                    ToledoTile(t("Find a room", "Lokaal zoeken"), Icons.Rounded.MeetingRoom, Modifier.weight(1f)) { findRoom = true }
                }
            }
            if (toledo.signedIn) {
                if (toledo.failed) item { EmptyNote(t("Couldn't refresh Toledo. Pull down to try again.", "Kon Toledo niet vernieuwen. Trek omlaag om opnieuw te proberen.")) }
                item { SectionTitle("Deadlines") }
                if (deadlines.isEmpty()) item { EmptyNote(t("Nothing due in the coming weeks.", "De komende weken hoef je niets in te dienen.")) }
                deadlines.groupBy { it.start.toLocalDate() }.forEach { (day, entries) ->
                    item { Text(day.relative(state.today), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(entries) { DayItemRow(DayItem.Entry(it), day, onEvent = {}) }
                }
                item { SectionTitle(t("Courses", "Vakken")) }
                if (toledo.courses.size > 6) item {
                    OutlinedTextField(
                        query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { Text(t("Search courses", "Zoek vakken")) }, shape = MaterialTheme.shapes.medium,
                    )
                }
                if (courses.isEmpty() && !toledo.loading) item { EmptyNote(t("No courses found.", "Geen vakken gevonden.")) }
                items(courses, key = { it.id }) { CourseRow(it) { onCourse(it.id) } }
                if (toledo.news.isNotEmpty()) {
                    item { SectionTitle(t("Announcements", "Aankondigingen")) }
                    items(toledo.news) { AnnouncementCard(it, true, actions) }
                }
            }
            item { SectionTitle(t("Class timetable", "Lessenrooster")) }
            item { TimetableCard(state, actions) }
            if (toledo.signedIn) item { TextButton(actions.logOutToledo) { Text(t("Log out of Toledo", "Uitloggen bij Toledo")) } }
        }
    }
}

@Composable
private fun LoginCard(toledo: ToledoState, actions: UiActions) {
    val colors = MaterialTheme.colorScheme
    Card(colors = CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text(if (toledo.expired) t("Log in to Toledo again", "Log opnieuw in bij Toledo") else t("Log in to Toledo", "Log in bij Toledo"), style = MaterialTheme.typography.titleMedium)
            Text(
                if (toledo.failed) t("Couldn't reach Toledo. Check your connection and try again.", "Kon Toledo niet bereiken. Controleer je verbinding en probeer opnieuw.")
                else t("See your courses, files, announcements, grades and deadlines here. You log in on KU Leuven's own page.", "Zie hier je vakken, bestanden, aankondigingen, punten en deadlines. Je logt in op de pagina van KU Leuven zelf."),
            )
            Button({ actions.open(Toledo.LOGIN) }, Modifier.fillMaxWidth(), enabled = !toledo.loading) {
                if (toledo.loading) CircularProgressIndicator(Modifier.padding(4.dp)) else Text(t("Log in with KU Leuven", "Inloggen met KU Leuven"))
            }
        }
    }
}

@Composable
private fun ToledoTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick, modifier, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 4.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun CourseRow(course: Course, onClick: () -> Unit) {
    val color = LocalCourseColors.current[course.name] ?: MaterialTheme.colorScheme.primary
    Card(onClick, colors = CardDefaults.cardColors(tint(color), MaterialTheme.colorScheme.onSurface)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(MaterialTheme.shapes.medium).background(color), Alignment.Center) {
                Icon(
                    if (course.community) Icons.Rounded.Groups else Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = if (course.community) "Community" else null, tint = Color.White,
                )
            }
            Text(course.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun AnnouncementCard(announcement: Announcement, showCourse: Boolean, actions: UiActions) {
    var open by rememberSaveable(announcement.id) { mutableStateOf(false) }
    Card({ open = !open }, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(4.dp)) {
            Text(announcement.title, style = MaterialTheme.typography.titleMedium)
            val color = LocalCourseColors.current[announcement.course].takeIf { showCourse }
            if (color != null) Box(Modifier.size(width = 32.dp, height = 4.dp).clip(CircleShape).background(color))
            Text(
                listOfNotNull(announcement.course.takeIf { showCourse }, announcement.posted?.day()).joinToString(" · "),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
            if (open) Box(Modifier.padding(top = 8.dp)) { HtmlText(announcement.html, actions.openLink) }
        }
    }
}

@Composable
private fun TimetableCard(state: AppState, actions: UiActions) {
    val source = CalendarSource.TIMETABLE
    val linked = state.hasTimetable
    val loading = !linked && (state.timetableImport == TimetableImportState.LOADING || state.connecting == source)
    var open by rememberSaveable(linked) { mutableStateOf(false) }
    // Not saved across process death, because the link gives access to the student's calendar.
    var link by remember(linked) { mutableStateOf("") }
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (linked) t("In your agenda", "In je agenda") else if (loading) t("Loading from KU Loket…", "Laden uit KU Loket…") else t("Not in your agenda yet", "Nog niet in je agenda"),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                )
                if (linked) TextButton({ actions.disconnect(source) }) { Text(t("Remove", "Verwijderen")) }
                if (loading) CircularProgressIndicator(Modifier.size(24.dp))
            }
            if (!linked && !loading) {
                if (state.timetableImport == TimetableImportState.NO_LINK) {
                    Text(t("KU Loket has no calendar for you yet. Turn on Agenda Sync there, then close the page.", "KU Loket heeft nog geen agenda voor jou. Zet daar Agenda Sync aan en sluit dan de pagina."))
                    Button({ actions.open(KuLoket.AGENDA_SYNC) }, Modifier.fillMaxWidth()) { Text(t("Turn on in KU Loket", "Aanzetten in KU Loket")) }
                } else {
                    if (state.timetableImport == TimetableImportState.FAILED) Text(t("KU Loket needs you to log in once more.", "Je moet nog eens inloggen bij KU Loket."))
                    Button({ actions.open(KuLoket.FEED) }, Modifier.fillMaxWidth()) { Text(t("Load my timetable", "Mijn lessenrooster laden")) }
                }
                TextButton({ open = !open }) { Text(if (open) t("Close", "Sluiten") else t("Use a calendar link instead", "Gebruik een agendalink")) }
            }
            if (open && !linked) {
                OutlinedTextField(
                    link, { link = it }, Modifier.fillMaxWidth(),
                    label = { Text(t("Calendar link", "Agendalink")) }, placeholder = { Text("https://…/calendar.ics") }, singleLine = true,
                )
                Text(
                    t("The link stays on this phone. Anyone who has it can read your timetable, so don't share it.", "De link blijft op deze telefoon. Wie de link heeft, kan je rooster lezen, dus deel hem niet."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                )
                Button({ actions.connect(source, link) }, enabled = link.isNotBlank() && !loading) { Text(t("Save link", "Link bewaren")) }
            }
        }
    }
}
