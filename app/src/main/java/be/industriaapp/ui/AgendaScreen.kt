package be.industriaapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import be.industriaapp.AppState
import be.industriaapp.data.CalendarSource
import be.industriaapp.t
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.launch

private const val WEEKS_BACK = 2
private const val WEEKS = WEEKS_BACK + 30

@Composable
fun AgendaScreen(state: AppState, onEvent: (Int) -> Unit, onPersonal: (Long) -> Unit, onShift: () -> Unit, onRoom: (String) -> Unit, onAdd: (LocalDate) -> Unit, onConnect: () -> Unit, onSettings: () -> Unit, show: LocalDate? = null, onShown: () -> Unit = {}) {
    var selected by rememberSaveable { mutableStateOf(state.today) }
    var classes by rememberSaveable { mutableStateOf(true) }
    var activities by rememberSaveable { mutableStateOf(true) }
    var personal by rememberSaveable { mutableStateOf(true) }
    val firstMonday = state.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(WEEKS_BACK.toLong())
    val pager = rememberPagerState(ChronoUnit.WEEKS.between(firstMonday, selected).toInt().coerceIn(0, WEEKS - 1)) { WEEKS }
    val scope = rememberCoroutineScope()
    fun go(day: LocalDate) {
        selected = day
        scope.launch { pager.animateScrollToPage(ChronoUnit.WEEKS.between(firstMonday, day).toInt().coerceIn(0, WEEKS - 1)) }
    }
    // The search asked for a day.
    LaunchedEffect(show) {
        if (show != null) {
            go(show)
            onShown()
        }
    }
    fun visible(day: LocalDate) = state.dayItems(day).filter {
        when (it) {
            is DayItem.Activity, is DayItem.OwnShift -> activities
            is DayItem.ExamItem -> classes
            is DayItem.Entry -> if (it.entry.source == CalendarSource.PHONE) personal else classes
            is DayItem.Personal -> personal
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { ScreenTitle("Agenda") }
                if (selected != state.today) TextButton({ go(state.today) }) { Text(t("Today", "Vandaag", "Aujourd'hui")) }
                IconButton(onSettings) { Icon(Icons.Rounded.Settings, t("Agenda settings", "Instellingen agenda", "Réglages de l'agenda")) }
            }
            HorizontalPager(pager, Modifier.fillMaxWidth()) { week ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    repeat(7) { i ->
                        val day = firstMonday.plusDays(week * 7L + i)
                        DayCell(day, day == selected, day == state.today, visible(day), Modifier.weight(1f)) { selected = day }
                    }
                }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(activities, { activities = !activities }, { Text("Industria") })
                        FilterChip(classes, { classes = !classes }, { Text(t("Classes", "Lessen", "Cours")) })
                        FilterChip(personal, { personal = !personal }, { Text(t("Personal", "Persoonlijk", "Personnel")) })
                    }
                }
                item { SectionTitle(selected.relative(state.today)) }
                val items = visible(selected)
                items(items) { DayItemRow(it, selected, onEvent, onPersonal, onShift, onRoom) }
                if (items.isEmpty()) {
                    item { EmptyNote(t("Nothing planned.", "Niets gepland.", "Rien de prévu.")) }
                    state.upcoming.firstOrNull { it.start.toLocalDate() > selected }?.takeIf { activities }?.let { next ->
                        item {
                            TextButton({ go(next.start.toLocalDate()) }) {
                                Text(t("Go to ${next.title}, ${next.start.toLocalDate().short()}", "Ga naar ${next.title}, ${next.start.toLocalDate().short()}", "Aller à ${next.title}, ${next.start.toLocalDate().short()}"))
                            }
                        }
                    }
                }
                if (!state.hasTimetable) item {
                    TextButton(onConnect) { Text(t("Add your class timetable", "Voeg je lessenrooster toe", "Ajoute ton horaire de cours")) }
                }
                // Room to scroll the last item above the button.
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
        ExtendedFloatingActionButton(
            { onAdd(selected) }, Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Text(t("Add", "Toevoegen", "Ajouter"), Modifier.padding(start = 8.dp))
        }
    }
}

/** From the student, in this app or in another calendar on the phone. */
private val DayItem.own get() = this is DayItem.Personal || (this is DayItem.Entry && entry.source == CalendarSource.PHONE)

@Composable
private fun DayCell(
    day: LocalDate, selected: Boolean, today: Boolean, items: List<DayItem>, modifier: Modifier, onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val content = when {
        selected -> colors.onPrimary
        today -> colors.primary
        else -> colors.onSurface
    }
    Column(
        modifier.padding(2.dp).clip(MaterialTheme.shapes.medium)
            .background(if (selected) colors.primary else Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = t("${day.long()}, ${items.size} planned", "${day.long()}, ${items.size} gepland", "${day.long()}, ${items.size} prévus")
            }
            .padding(vertical = 10.dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
    ) {
        Text(day.short().substringBefore(' '), color = content, style = MaterialTheme.typography.labelMedium)
        Text("${day.dayOfMonth}", color = content, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.height(6.dp), Arrangement.spacedBy(3.dp)) {
            if (items.any { it is DayItem.Activity || it is DayItem.OwnShift }) Dot(LogoRed)
            if (items.any { it is DayItem.ExamItem }) Dot(ExamColor)
            if (items.any { it.own }) Dot(PersonalColor)
            if (items.any { it is DayItem.Entry && !it.own }) Dot(if (selected) colors.onPrimary else colors.primary)
        }
    }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(6.dp).clip(CircleShape).background(color))
